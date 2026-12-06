create or replace function private.nighthex_impl_touch_my_device_session(p_device_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  v_user_id uuid := (select auth.uid());
  v_updated integer;
begin
  if v_user_id is null or p_device_id is null then
    raise exception 'Authentication and device identity are required' using errcode = '42501';
  end if;
  if not public.is_account_active() then
    raise exception 'Account access is disabled' using errcode = '42501';
  end if;
  update public.user_device_sessions
  set last_seen_at = now()
  where user_id = v_user_id and device_id = p_device_id;
  get diagnostics v_updated = row_count;
  return v_updated > 0;
end;
$$;

create or replace function public.touch_my_device_session(p_device_id uuid)
returns boolean
language sql
volatile
security invoker
set search_path = ''
as $$ select private.nighthex_impl_touch_my_device_session(p_device_id); $$;

revoke all on function public.touch_my_device_session(uuid) from public, anon, authenticated;
grant execute on function public.touch_my_device_session(uuid) to authenticated;
grant execute on function private.nighthex_impl_touch_my_device_session(uuid) to authenticated;

create or replace function private.nighthex_impl_admin_get_member_presence()
returns table(user_id uuid, last_seen_at timestamptz, is_online boolean)
language plpgsql
stable
security definer
set search_path = ''
as $$
begin
  if (select auth.uid()) is null or not exists (
    select 1 from public.app_admins a where a.user_id = (select auth.uid())
  ) then
    raise exception 'Administrator permission required' using errcode = '42501';
  end if;

  return query
  select p.id,
         max(s.last_seen_at) as last_seen_at,
         coalesce(bool_or(s.last_seen_at > now() - interval '3 minutes'), false) as is_online
  from public.user_profiles p
  left join public.user_device_sessions s on s.user_id = p.id
  where p.id <> (select auth.uid())
  group by p.id;
end;
$$;

create or replace function public.admin_get_member_presence()
returns table(user_id uuid, last_seen_at timestamptz, is_online boolean)
language sql
stable
security invoker
set search_path = ''
as $$ select * from private.nighthex_impl_admin_get_member_presence(); $$;

revoke all on function public.admin_get_member_presence() from public, anon, authenticated;
grant execute on function public.admin_get_member_presence() to authenticated;
grant execute on function private.nighthex_impl_admin_get_member_presence() to authenticated;
