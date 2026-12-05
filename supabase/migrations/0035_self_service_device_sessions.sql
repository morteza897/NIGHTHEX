create or replace function public.get_my_device_sessions()
returns table(device_id uuid, created_at timestamptz, last_seen_at timestamptz)
language sql
stable
security definer
set search_path = ''
as $$
  select s.device_id, s.created_at, s.last_seen_at
  from public.user_device_sessions s
  where s.user_id = (select auth.uid())
  order by s.last_seen_at desc;
$$;

create or replace function public.revoke_my_device_session(p_device_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  removed_count integer;
begin
  if (select auth.uid()) is null or p_device_id is null then
    raise exception 'Sign-in and device identity are required' using errcode = '42501';
  end if;
  delete from public.user_device_sessions
  where user_id = (select auth.uid()) and device_id = p_device_id;
  get diagnostics removed_count = row_count;
  return removed_count > 0;
end;
$$;

revoke all on function public.get_my_device_sessions() from public, anon;
grant execute on function public.get_my_device_sessions() to authenticated;
revoke all on function public.revoke_my_device_session(uuid) from public, anon;
grant execute on function public.revoke_my_device_session(uuid) to authenticated;
