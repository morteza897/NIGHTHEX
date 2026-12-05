-- NIGHTHEX multi-provider cloud allocation foundation.
-- 100 accounts maximum; 10 GiB logical allocation per account.
-- Only the currently configured Supabase Free storage pool is active (1 GiB shared).
-- Additional provider rows are placeholders and contribute zero capacity until configured.

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;
grant usage on schema private to authenticated;

create table if not exists private.cloud_storage_settings (
    singleton boolean primary key default true check (singleton),
    max_members integer not null check (max_members > 0),
    per_user_quota_bytes bigint not null check (per_user_quota_bytes > 0),
    updated_at timestamptz not null default now()
);

insert into private.cloud_storage_settings(singleton, max_members, per_user_quota_bytes)
values (true, 100, 10737418240)
on conflict (singleton) do update
set max_members = excluded.max_members,
    per_user_quota_bytes = excluded.per_user_quota_bytes,
    updated_at = now();

create table if not exists private.cloud_storage_providers (
    provider_key text primary key,
    display_name text not null,
    enabled boolean not null default false,
    capacity_bytes bigint,
    priority integer not null default 100,
    created_at timestamptz not null default now(),
    check (capacity_bytes is null or capacity_bytes >= 0)
);

insert into private.cloud_storage_providers
    (provider_key, display_name, enabled, capacity_bytes, priority)
values
    ('supabase_primary', 'Supabase', true, 1073741824, 10),
    ('cloudflare_r2', 'Cloudflare R2', false, null, 20),
    ('backblaze_b2', 'Backblaze B2', false, null, 30),
    ('amazon_s3', 'Amazon S3', false, null, 40)
on conflict (provider_key) do nothing;

create table if not exists private.user_cloud_quotas (
    user_id uuid primary key references auth.users(id) on delete cascade,
    quota_bytes bigint not null,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    check (quota_bytes > 0)
);

alter table private.cloud_storage_settings enable row level security;
alter table private.cloud_storage_providers enable row level security;
alter table private.user_cloud_quotas enable row level security;

drop policy if exists "Authenticated users can read cloud settings" on private.cloud_storage_settings;
create policy "Authenticated users can read cloud settings"
on private.cloud_storage_settings for select to authenticated using (true);

drop policy if exists "Authenticated users can read cloud providers" on private.cloud_storage_providers;
create policy "Authenticated users can read cloud providers"
on private.cloud_storage_providers for select to authenticated using (true);

drop policy if exists "Users can read their own cloud quota" on private.user_cloud_quotas;
create policy "Users can read their own cloud quota"
on private.user_cloud_quotas for select to authenticated
using (user_id = (select auth.uid()));

grant select on private.cloud_storage_settings to authenticated;
grant select on private.cloud_storage_providers to authenticated;
grant select on private.user_cloud_quotas to authenticated;
revoke insert, update, delete on private.cloud_storage_settings from anon, authenticated;
revoke insert, update, delete on private.cloud_storage_providers from anon, authenticated;
revoke insert, update, delete on private.user_cloud_quotas from anon, authenticated;

create or replace function private.assign_nighthex_cloud_quota()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_quota bigint;
begin
    select per_user_quota_bytes into v_quota
    from private.cloud_storage_settings
    where singleton = true;

    insert into private.user_cloud_quotas(user_id, quota_bytes)
    values (new.id, coalesce(v_quota, 10737418240))
    on conflict (user_id) do nothing;

    return new;
end;
$$;

revoke all on function private.assign_nighthex_cloud_quota() from public, anon, authenticated;

drop trigger if exists nighthex_assign_cloud_quota on auth.users;
create trigger nighthex_assign_cloud_quota
after insert on auth.users
for each row execute function private.assign_nighthex_cloud_quota();

insert into private.user_cloud_quotas(user_id, quota_bytes)
select u.id, s.per_user_quota_bytes
from auth.users u
cross join private.cloud_storage_settings s
where s.singleton = true
on conflict (user_id) do update
set quota_bytes = excluded.quota_bytes,
    updated_at = now();

create or replace function private.enforce_nighthex_member_limit()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_limit integer;
    v_count bigint;
begin
    perform pg_advisory_xact_lock(hashtextextended('nighthex-member-cap', 0));

    select max_members into v_limit
    from private.cloud_storage_settings
    where singleton = true;

    select count(*) into v_count from auth.users;

    if v_count >= coalesce(v_limit, 100) then
        raise exception using
            errcode = 'P0001',
            message = 'NIGHTHEX_MEMBER_LIMIT_REACHED';
    end if;

    return new;
end;
$$;

revoke all on function private.enforce_nighthex_member_limit() from public, anon, authenticated;

drop trigger if exists nighthex_enforce_member_limit on auth.users;
create trigger nighthex_enforce_member_limit
before insert on auth.users
for each row execute function private.enforce_nighthex_member_limit();

create or replace function private.can_upload_to_cloud(
    p_user_id uuid,
    p_new_size bigint,
    p_exclude_object_id uuid
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_limit bigint;
    v_user_used bigint;
    v_global_used bigint;
    v_active_capacity bigint;
begin
    if auth.uid() is null or auth.uid() <> p_user_id or p_new_size <= 0 then
        return false;
    end if;

    perform pg_advisory_xact_lock(hashtextextended('nighthex-cloud-quota-global', 0));

    select quota_bytes into v_user_limit
    from private.user_cloud_quotas
    where user_id = p_user_id;

    if v_user_limit is null then
        return false;
    end if;

    select coalesce(sum(coalesce(nullif(o.metadata->>'size', '')::bigint, 0)), 0)
    into v_user_used
    from storage.objects o
    where o.bucket_id = 'nighthex-user-files'
      and (storage.foldername(o.name))[1] = p_user_id::text
      and o.id is distinct from p_exclude_object_id;

    select coalesce(sum(coalesce(nullif(o.metadata->>'size', '')::bigint, 0)), 0)
    into v_global_used
    from storage.objects o
    where o.id is distinct from p_exclude_object_id;

    select coalesce(sum(capacity_bytes), 0)
    into v_active_capacity
    from private.cloud_storage_providers
    where enabled = true
      and capacity_bytes is not null;

    return (v_user_used + p_new_size <= v_user_limit)
       and (v_global_used + p_new_size <= v_active_capacity);
end;
$$;

revoke all on function private.can_upload_to_cloud(uuid, bigint, uuid) from public, anon;
grant execute on function private.can_upload_to_cloud(uuid, bigint, uuid) to authenticated;

drop policy if exists "Members upload their own NIGHTHEX files" on storage.objects;
create policy "Members upload their own NIGHTHEX files"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
    and private.can_upload_to_cloud(
        (select auth.uid()),
        coalesce(nullif(metadata->>'size', '')::bigint, 0),
        id
    )
);

drop policy if exists "Members update their own NIGHTHEX files" on storage.objects;
create policy "Members update their own NIGHTHEX files"
on storage.objects for update to authenticated
using (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
)
with check (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
    and private.can_upload_to_cloud(
        (select auth.uid()),
        coalesce(nullif(metadata->>'size', '')::bigint, 0),
        id
    )
);

create or replace function public.get_my_cloud_quota()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
    select jsonb_build_object(
        'allocated_bytes', q.quota_bytes,
        'used_bytes', coalesce((
            select sum(coalesce(nullif(o.metadata->>'size', '')::bigint, 0))
            from storage.objects o
            where o.bucket_id = 'nighthex-user-files'
              and (storage.foldername(o.name))[1] = (select auth.uid())::text
        ), 0),
        'active_capacity_bytes', coalesce((
            select sum(p.capacity_bytes)
            from private.cloud_storage_providers p
            where p.enabled = true and p.capacity_bytes is not null
        ), 0),
        'active_provider_count', (
            select count(*) from private.cloud_storage_providers p where p.enabled = true
        ),
        'max_members', (
            select s.max_members from private.cloud_storage_settings s where s.singleton = true
        ),
        'providers', coalesce((
            select jsonb_agg(jsonb_build_object(
                'key', p.provider_key,
                'name', p.display_name,
                'enabled', p.enabled,
                'capacity_bytes', p.capacity_bytes
            ) order by p.priority)
            from private.cloud_storage_providers p
        ), '[]'::jsonb)
    )
    from private.user_cloud_quotas q
    where q.user_id = (select auth.uid());
$$;

revoke all on function public.get_my_cloud_quota() from public, anon;
grant execute on function public.get_my_cloud_quota() to authenticated;
