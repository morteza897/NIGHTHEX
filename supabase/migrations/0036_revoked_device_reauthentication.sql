create table if not exists public.user_revoked_devices (
  user_id uuid not null references auth.users(id) on delete cascade,
  device_id uuid not null,
  revoked_at timestamptz not null default now(),
  primary key (user_id, device_id)
);
alter table public.user_revoked_devices enable row level security;
revoke all on public.user_revoked_devices from anon, authenticated;

create or replace function public.register_my_device(p_device_id uuid, p_reauth boolean default false)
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
    raise exception 'Sign-in and device identity are required' using errcode = '42501';
  end if;
  if not public.is_account_active() then
    raise exception 'Account access is disabled' using errcode = '42501';
  end if;
  perform pg_advisory_xact_lock(hashtextextended(current_user_id::text, 0));
  if exists (select 1 from public.user_revoked_devices r
    where r.user_id = current_user_id and r.device_id = p_device_id) then
    if not coalesce(p_reauth, false) then return false; end if;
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
