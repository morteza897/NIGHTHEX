-- Give every device an independent ntfy fallback topic. This prevents a removed
-- channel member from continuing to receive messages through a shared topic.
create or replace function private.nighthex_impl_get_or_create_nighthex_ntfy_topic(p_device_id text)
returns text
language plpgsql
security definer
set search_path = ''
as $function$
declare
  v_user_id uuid := (select auth.uid());
  v_topic text;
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
  if not exists (
    select 1 from public.channel_members cm
    join public.channels c on c.id = cm.channel_id
    where cm.user_id = v_user_id and lower(c.name) = 'nighthex'
  ) then
    raise exception 'NIGHTHEX channel membership required' using errcode = '42501';
  end if;

  perform pg_advisory_xact_lock(
    hashtextextended(v_user_id::text || ':' || p_device_id, 0)
  );

  select p.ntfy_topic into v_topic
  from public.nighthex_push_tokens p
  where p.user_id = v_user_id and p.device_id = p_device_id;

  if v_topic is not null then
    return v_topic;
  end if;

  v_topic := 'nhx_' || encode(extensions.gen_random_bytes(32), 'hex');

  insert into public.nighthex_push_tokens(user_id, device_id, ntfy_topic, updated_at)
  values (v_user_id, p_device_id, v_topic, now())
  on conflict (user_id, device_id) do update
    set ntfy_topic = excluded.ntfy_topic, updated_at = now()
  returning ntfy_topic into v_topic;

  return v_topic;
end;
$function$;

-- Existing installations previously shared one topic across all devices.
-- Rotate to unique per-device topics; Android refreshes them on every resume.
delete from public.nighthex_push_tokens p
where not exists (
  select 1
  from public.channel_members cm
  join public.channels c on c.id = cm.channel_id
  where cm.user_id = p.user_id and lower(c.name) = 'nighthex'
);

update public.nighthex_push_tokens
set ntfy_topic = 'nhx_' || encode(extensions.gen_random_bytes(32), 'hex'),
    updated_at = now();

create or replace function private.revoke_nighthex_ntfy_topics_on_membership_change()
returns trigger
language plpgsql
security definer
set search_path = ''
as $function$
begin
  if exists (
    select 1 from public.channels c
    where c.id = old.channel_id and lower(c.name) = 'nighthex'
  ) and (
    tg_op = 'DELETE'
    or old.user_id is distinct from new.user_id
    or old.channel_id is distinct from new.channel_id
  ) then
    delete from public.nighthex_push_tokens
    where user_id = old.user_id;
  end if;

  if tg_op = 'DELETE' then
    return old;
  end if;
  return new;
end;
$function$;

revoke all on function private.revoke_nighthex_ntfy_topics_on_membership_change() from public, anon, authenticated;

drop trigger if exists nighthex_revoke_ntfy_topic_after_member_delete on public.channel_members;
create trigger nighthex_revoke_ntfy_topic_after_member_delete
after delete on public.channel_members
for each row execute function private.revoke_nighthex_ntfy_topics_on_membership_change();

drop trigger if exists nighthex_revoke_ntfy_topic_after_member_update on public.channel_members;
create trigger nighthex_revoke_ntfy_topic_after_member_update
after update of channel_id, user_id on public.channel_members
for each row execute function private.revoke_nighthex_ntfy_topics_on_membership_change();

revoke all on function private.nighthex_impl_get_or_create_nighthex_ntfy_topic(text) from public, anon;
grant execute on function private.nighthex_impl_get_or_create_nighthex_ntfy_topic(text) to authenticated, service_role;
