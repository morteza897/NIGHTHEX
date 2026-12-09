-- Do not issue ntfy topics or push notifications to actively suspended/blocked users.
create or replace function private.nighthex_impl_get_or_create_nighthex_ntfy_topic(p_device_id text)
returns text language plpgsql security definer set search_path=''
as $$
declare v_user_id uuid := (select auth.uid()); v_topic text;
begin
 if v_user_id is null then raise exception 'Authentication required' using errcode='28000'; end if;
 if not public.is_account_active() then raise exception 'Account access is disabled' using errcode='42501'; end if;
 if p_device_id is null or char_length(p_device_id) not between 8 and 128 then
   raise exception 'Invalid device identifier' using errcode='22023';
 end if;
 if not exists(select 1 from public.channel_members cm join public.channels c on c.id=cm.channel_id
   where cm.user_id=v_user_id and lower(c.name)='nighthex') then
   raise exception 'NIGHTHEX channel membership required' using errcode='42501';
 end if;
 if exists(select 1 from private.nighthex_channel_suspensions s join public.channels c on c.id=s.channel_id
   where s.user_id=v_user_id and lower(c.name)='nighthex' and s.expires_at>now()) then
   raise exception 'NIGHTHEX channel access is temporarily suspended' using errcode='42501';
 end if;
 perform pg_advisory_xact_lock(hashtextextended(v_user_id::text || ':' || p_device_id,0));
 select p.ntfy_topic into v_topic from public.nighthex_push_tokens p
 where p.user_id=v_user_id and p.device_id=p_device_id;
 if v_topic is not null then return v_topic; end if;
 v_topic := 'nhx_' || encode(extensions.gen_random_bytes(32),'hex');
 insert into public.nighthex_push_tokens(user_id,device_id,ntfy_topic,updated_at)
 values(v_user_id,p_device_id,v_topic,now())
 on conflict(user_id,device_id) do update set ntfy_topic=excluded.ntfy_topic,updated_at=now()
 returning ntfy_topic into v_topic;
 return v_topic;
end;
$$;

create or replace function private.nighthex_impl_get_unsuspended_nighthex_recipients(
 p_channel_id uuid,p_excluded_user_id uuid
) returns table(user_id uuid)
language sql stable security definer set search_path=''
as $$
 select cm.user_id
 from public.channel_members cm
 where cm.channel_id=p_channel_id and cm.user_id<>p_excluded_user_id
 and not exists(select 1 from private.nighthex_channel_suspensions s
   where s.channel_id=cm.channel_id and s.user_id=cm.user_id and s.expires_at>now())
 and not exists(select 1 from public.account_status a where a.user_id=cm.user_id and a.is_blocked);
$$;
create or replace function public.get_unsuspended_nighthex_recipients(p_channel_id uuid,p_excluded_user_id uuid)
returns table(user_id uuid) language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_get_unsuspended_nighthex_recipients($1,$2); $$;
revoke all on function public.get_unsuspended_nighthex_recipients(uuid,uuid) from public,anon,authenticated;
grant execute on function public.get_unsuspended_nighthex_recipients(uuid,uuid) to service_role;
grant execute on function private.nighthex_impl_get_unsuspended_nighthex_recipients(uuid,uuid) to service_role;

create or replace function private.nighthex_impl_can_register_nighthex_fcm(p_user_id uuid)
returns boolean language sql stable security definer set search_path=''
as $$
 select exists(select 1 from public.channel_members cm join public.channels c on c.id=cm.channel_id
   where cm.user_id=p_user_id and lower(c.name)='nighthex')
 and not exists(select 1 from private.nighthex_channel_suspensions s join public.channels c on c.id=s.channel_id
   where s.user_id=p_user_id and lower(c.name)='nighthex' and s.expires_at>now())
 and not exists(select 1 from public.account_status a where a.user_id=p_user_id and a.is_blocked);
$$;
create or replace function public.can_register_nighthex_fcm(p_user_id uuid)
returns boolean language sql stable security invoker set search_path=''
as $$ select private.nighthex_impl_can_register_nighthex_fcm($1); $$;
revoke all on function public.can_register_nighthex_fcm(uuid) from public,anon,authenticated;
grant execute on function public.can_register_nighthex_fcm(uuid) to service_role;
grant execute on function private.nighthex_impl_can_register_nighthex_fcm(uuid) to service_role;

revoke all on all functions in schema private from public,anon;
