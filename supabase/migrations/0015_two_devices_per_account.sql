-- Limit each NIGHTHEX account to two registered devices.
-- A device remains registered for 30 days after its last successful check-in.
create table if not exists public.user_device_sessions (
    user_id uuid not null references auth.users(id) on delete cascade,
    device_id uuid not null,
    created_at timestamptz not null default now(),
    last_seen_at timestamptz not null default now(),
    primary key (user_id, device_id)
);

alter table public.user_device_sessions enable row level security;
revoke all on public.user_device_sessions from anon, authenticated;

create or replace function public.register_my_device(p_device_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    current_user_id uuid := (select auth.uid());
    existing_count integer;
begin
    if current_user_id is null or p_device_id is null then
        raise exception 'Sign-in and device identity are required'
            using errcode = '42501';
    end if;

    if not public.is_account_active() then
        raise exception 'Account access is disabled'
            using errcode = '42501';
    end if;

    delete from public.user_device_sessions
    where user_id = current_user_id
      and last_seen_at < now() - interval '30 days';

    update public.user_device_sessions
    set last_seen_at = now()
    where user_id = current_user_id
      and device_id = p_device_id;

    if found then
        return true;
    end if;

    perform pg_advisory_xact_lock(hashtextextended(current_user_id::text, 0));

    select count(*) into existing_count
    from public.user_device_sessions
    where user_id = current_user_id;

    if existing_count >= 2 then
        return false;
    end if;

    insert into public.user_device_sessions(user_id, device_id)
    values (current_user_id, p_device_id)
    on conflict (user_id, device_id) do update
      set last_seen_at = now();

    return true;
end;
$$;

create or replace function public.release_my_device(p_device_id uuid)
returns void
language sql
security definer
set search_path = ''
as $$
    delete from public.user_device_sessions
    where user_id = (select auth.uid())
      and device_id = p_device_id;
$$;

revoke all on function public.register_my_device(uuid) from public, anon;
grant execute on function public.register_my_device(uuid) to authenticated;
revoke all on function public.release_my_device(uuid) from public, anon;
grant execute on function public.release_my_device(uuid) to authenticated;
