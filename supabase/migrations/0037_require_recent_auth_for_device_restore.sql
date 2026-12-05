drop function if exists public.register_my_device(uuid);

create or replace function public.register_my_device(p_device_id uuid, p_reauth boolean default false)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  current_user_id uuid := (select auth.uid());
  existing_count integer;
  auth_time bigint;
begin
  if current_user_id is null or p_device_id is null then
    raise exception 'Sign-in and device identity are required' using errcode = '42501';
  end if;
  if not public.is_account_active() then
    raise exception 'Account access is disabled' using errcode = '42501';
  end if;
  perform pg_advisory_xact_lock(hashtextextended(current_user_id::text, 0));
  if exists (select 1 from public.user_revoked_devices r
    where r.user_id = current_user_id and r.device_id = p_device_id) then
    if not coalesce(p_reauth, false) then return false; end if;
    auth_time := nullif(auth.jwt() ->> 'auth_time', '')::bigint;
    if auth_time is null or extract(epoch from now())::bigint - auth_time > 300
       or auth_time > extract(epoch from now())::bigint then
      raise exception 'A fresh password sign-in is required to reauthorize this device'
        using errcode = '42501';
    end if;
    delete from public.user_revoked_devices
    where user_id = current_user_id and device_id = p_device_id;
  end if;
  delete from public.user_device_sessions
  where user_id = current_user_id and last_seen_at < now() - interval '30 days';
  update public.user_device_sessions set last_seen_at = now()
  where user_id = current_user_id and device_id = p_device_id;
  if found then return true; end if;
  select count(*) into existing_count from public.user_device_sessions where user_id = current_user_id;
  if existing_count >= 2 then return false; end if;
  insert into public.user_device_sessions(user_id, device_id) values (current_user_id, p_device_id)
  on conflict (user_id, device_id) do update set last_seen_at = now();
  return true;
end;
$$;

create or replace function public.revoke_my_device_session(p_device_id uuid)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
  current_user_id uuid := (select auth.uid());
  removed_count integer;
begin
  if current_user_id is null or p_device_id is null then
    raise exception 'Sign-in and device identity are required' using errcode = '42501';
  end if;
  insert into public.user_revoked_devices(user_id, device_id)
  values (current_user_id, p_device_id)
  on conflict (user_id, device_id) do update set revoked_at = now();
  delete from public.user_device_sessions
  where user_id = current_user_id and device_id = p_device_id;
  get diagnostics removed_count = row_count;
  return removed_count > 0;
end;
$$;

revoke all on function public.register_my_device(uuid, boolean) from public, anon;
grant execute on function public.register_my_device(uuid, boolean) to authenticated;
revoke all on function public.revoke_my_device_session(uuid) from public, anon;
grant execute on function public.revoke_my_device_session(uuid) to authenticated;
