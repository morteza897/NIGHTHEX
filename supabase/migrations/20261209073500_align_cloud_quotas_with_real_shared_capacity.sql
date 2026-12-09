-- Align every member's upload ceiling with the real shared provider capacity.
-- The global capacity check remains authoritative; per-member ceilings are not additive.
update private.cloud_storage_settings
set per_user_quota_bytes = 1073741824,
    updated_at = now()
where singleton = true;

update private.user_cloud_quotas
set quota_bytes = 1073741824,
    updated_at = now();

create or replace function private.assign_nighthex_cloud_quota()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_quota bigint;
begin
    select per_user_quota_bytes into v_quota
    from private.cloud_storage_settings
    where singleton = true;

    insert into private.user_cloud_quotas(user_id, quota_bytes)
    values (new.id, coalesce(v_quota, 1073741824))
    on conflict (user_id) do update
      set quota_bytes = excluded.quota_bytes,
          updated_at = now();

    return new;
end;
$function$;

create or replace function public.get_my_cloud_quota()
returns jsonb
language sql
stable
set search_path = ''
as $function$
    select jsonb_build_object(
        'allocated_bytes', coalesce((
            select sum(p.capacity_bytes)
            from private.cloud_storage_providers p
            where p.enabled = true and p.capacity_bytes is not null
        ), 0),
        'used_bytes', coalesce((
            select sum(coalesce(nullif(o.metadata->>'size', '')::bigint, 0))
            from storage.objects o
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
    where (select auth.uid()) is not null;
$function$;
