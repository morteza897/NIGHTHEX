-- Restrict unread counters and read receipts to active NIGHTHEX members.
create or replace function public.get_nighthex_unread_count()
returns bigint
language sql
stable
security definer
set search_path to ''
as $function$
  select count(*)
  from public.channel_posts p
  join public.channels c on c.id = p.channel_id
  where (select auth.uid()) is not null
    and (select public.is_account_active())
    and lower(c.name) = 'nighthex'
    and exists (
      select 1
      from public.channel_members cm
      where cm.channel_id = c.id
        and cm.user_id = (select auth.uid())
    )
    and p.deleted_at is null
    and p.author_id <> (select auth.uid())
    and p.created_at > coalesce(
      (select r.last_read_at
       from public.nighthex_read_cursors r
       where r.user_id = (select auth.uid())),
      'epoch'::timestamptz
    );
$function$;

create or replace function public.mark_nighthex_read()
returns timestamptz
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_user_id uuid := (select auth.uid());
  v_now timestamptz := now();
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  if not public.is_account_active() then
    raise exception 'Account access is disabled' using errcode = '42501';
  end if;

  if not exists (
    select 1
    from public.channel_members cm
    join public.channels c on c.id = cm.channel_id
    where cm.user_id = v_user_id
      and lower(c.name) = 'nighthex'
  ) then
    raise exception 'NIGHTHEX channel membership required' using errcode = '42501';
  end if;

  insert into public.nighthex_read_cursors(user_id, last_read_at, updated_at)
  values (v_user_id, v_now, v_now)
  on conflict (user_id) do update
    set last_read_at = greatest(
      public.nighthex_read_cursors.last_read_at,
      excluded.last_read_at
    ),
    updated_at = excluded.updated_at;

  return v_now;
end;
$function$;

create or replace function public.register_nighthex_push_token(
  p_device_id text,
  p_fcm_token text
)
returns boolean
language plpgsql
security definer
set search_path to ''
as $function$
declare
  v_user_id uuid := (select auth.uid());
begin
  if v_user_id is null then
    raise exception 'Authentication required' using errcode = '28000';
  end if;

  if not public.is_account_active() then
    raise exception 'Account access is disabled' using errcode = '42501';
  end if;

  if p_device_id is null or char_length(p_device_id) not between 8 and 128 then
    raise exception 'Invalid device identifier' using errcode = '22023';
  end if;

  if p_fcm_token is null or char_length(p_fcm_token) not between 20 and 4096 then
    raise exception 'Invalid FCM token' using errcode = '22023';
  end if;

  if not exists (
    select 1
    from public.channel_members cm
    join public.channels c on c.id = cm.channel_id
    where cm.user_id = v_user_id
      and lower(c.name) = 'nighthex'
  ) then
    raise exception 'NIGHTHEX channel membership required' using errcode = '42501';
  end if;

  insert into public.nighthex_push_tokens(user_id, device_id, fcm_token, updated_at)
  values (v_user_id, p_device_id, p_fcm_token, now())
  on conflict (user_id, device_id)
  do update set fcm_token = excluded.fcm_token, updated_at = now();

  return true;
end;
$function$;

drop policy if exists "Active users can create their own profile" on public.user_profiles;
create policy "Active users can create their own profile"
on public.user_profiles for insert to authenticated
with check ((select public.is_account_active()) and (select auth.uid()) = id);

drop policy if exists "Active users can update their own profile" on public.user_profiles;
create policy "Active users can update their own profile"
on public.user_profiles for update to authenticated
using ((select public.is_account_active()) and (select auth.uid()) = id)
with check ((select public.is_account_active()) and (select auth.uid()) = id);

drop policy if exists "Active users can view profiles" on public.user_profiles;
create policy "Active users can view profiles" on public.user_profiles for select to authenticated
using ((select public.is_account_active()));
