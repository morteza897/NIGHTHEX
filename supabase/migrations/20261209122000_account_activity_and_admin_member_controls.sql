create or replace function private.nighthex_impl_get_my_account_activity()
returns table(account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint)
language plpgsql stable security definer set search_path=''
as $$
declare v_uid uuid := (select auth.uid());
begin
 if v_uid is null then raise exception 'Authentication required' using errcode='42501'; end if;
 return query
 select u.created_at,
        (select max(s.last_seen_at) from public.user_device_sessions s where s.user_id=v_uid),
        (select count(*) from public.user_device_sessions s where s.user_id=v_uid and s.last_seen_at > now()-interval '30 days'),
        (select count(*) from public.channel_posts p where p.author_id=v_uid),
        (select count(*) from public.channel_members m where m.user_id=v_uid)
 from auth.users u where u.id=v_uid;
end $$;

create or replace function public.get_my_account_activity()
returns table(account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint)
language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_get_my_account_activity(); $$;

create or replace function private.nighthex_impl_admin_get_member_detail(p_user_id uuid)
returns table(user_id uuid,username text,display_name text,account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint,is_blocked boolean,block_reason text)
language plpgsql stable security definer set search_path=''
as $$
begin
 if (select auth.uid()) is null or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 return query
 select p.id,p.username,p.display_name,u.created_at,
        (select max(s.last_seen_at) from public.user_device_sessions s where s.user_id=p.id),
        (select count(*) from public.user_device_sessions s where s.user_id=p.id and s.last_seen_at>now()-interval '30 days'),
        (select count(*) from public.channel_posts cp where cp.author_id=p.id),
        (select count(*) from public.channel_members cm where cm.user_id=p.id),
        coalesce(ast.is_blocked,false),ast.block_reason
 from public.user_profiles p join auth.users u on u.id=p.id
 left join public.account_status ast on ast.user_id=p.id
 where p.id=p_user_id and p.id<>(select auth.uid());
end $$;

create or replace function public.admin_get_member_detail(p_user_id uuid)
returns table(user_id uuid,username text,display_name text,account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint,is_blocked boolean,block_reason text)
language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_admin_get_member_detail($1); $$;

create or replace function private.nighthex_impl_admin_list_member_channels(p_user_id uuid)
returns table(channel_id uuid,channel_name text,is_private boolean,joined_at timestamptz,member_role text,is_suspended boolean,suspension_expires_at timestamptz,suspension_reason text)
language plpgsql stable security definer set search_path=''
as $$
begin
 if (select auth.uid()) is null or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 return query
 select c.id,c.name,c.is_private,cm.joined_at,cm.member_role,
        (s.user_id is not null and s.expires_at>now()),s.expires_at,s.reason
 from public.channel_members cm
 join public.channels c on c.id=cm.channel_id
 left join private.nighthex_channel_suspensions s on s.channel_id=cm.channel_id and s.user_id=cm.user_id
 where cm.user_id=p_user_id
 order by c.created_at asc;
end $$;

create or replace function public.admin_list_member_channels(p_user_id uuid)
returns table(channel_id uuid,channel_name text,is_private boolean,joined_at timestamptz,member_role text,is_suspended boolean,suspension_expires_at timestamptz,suspension_reason text)
language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_admin_list_member_channels($1); $$;

create or replace function private.nighthex_impl_admin_remove_member_from_channel(p_channel_id uuid,p_user_id uuid,p_reason text default null)
returns boolean language plpgsql security definer set search_path=''
as $$
declare v_owner uuid;
begin
 if (select auth.uid()) is null or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if p_user_id=(select auth.uid()) then raise exception 'Cannot remove yourself' using errcode='42501'; end if;
 select c.owner_id into v_owner from public.channels c where c.id=p_channel_id;
 if v_owner is null then raise exception 'Channel not found' using errcode='P0002'; end if;
 if v_owner=p_user_id then raise exception 'Cannot remove channel owner' using errcode='42501'; end if;
 delete from public.channel_members where channel_id=p_channel_id and user_id=p_user_id;
 return found;
end $$;

create or replace function public.admin_remove_member_from_channel(p_channel_id uuid,p_user_id uuid,p_reason text default null)
returns boolean language sql security invoker set search_path=''
as $$ select private.nighthex_impl_admin_remove_member_from_channel($1,$2,$3); $$;

create or replace function private.nighthex_impl_admin_restore_member_to_channel(p_channel_id uuid,p_user_id uuid)
returns boolean language plpgsql security definer set search_path=''
as $$
declare v_owner uuid;
begin
 if (select auth.uid()) is null or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if p_user_id=(select auth.uid()) then raise exception 'Invalid target member' using errcode='22023'; end if;
 select c.owner_id into v_owner from public.channels c where c.id=p_channel_id;
 if v_owner is null then raise exception 'Channel not found' using errcode='P0002'; end if;
 insert into public.channel_members(channel_id,user_id,member_role,joined_at)
 values(p_channel_id,p_user_id,'member',now())
 on conflict(channel_id,user_id) do nothing;
 return true;
end $$;

create or replace function public.admin_restore_member_to_channel(p_channel_id uuid,p_user_id uuid)
returns boolean language sql security invoker set search_path=''
as $$ select private.nighthex_impl_admin_restore_member_to_channel($1,$2); $$;

revoke all on function private.nighthex_impl_get_my_account_activity() from public,anon,authenticated;
revoke all on function private.nighthex_impl_admin_get_member_detail(uuid) from public,anon,authenticated;
revoke all on function private.nighthex_impl_admin_list_member_channels(uuid) from public,anon,authenticated;
revoke all on function private.nighthex_impl_admin_remove_member_from_channel(uuid,uuid,text) from public,anon,authenticated;
revoke all on function private.nighthex_impl_admin_restore_member_to_channel(uuid,uuid) from public,anon,authenticated;
revoke all on function public.get_my_account_activity() from public,anon;
revoke all on function public.admin_get_member_detail(uuid) from public,anon;
revoke all on function public.admin_list_member_channels(uuid) from public,anon;
revoke all on function public.admin_remove_member_from_channel(uuid,uuid,text) from public,anon;
revoke all on function public.admin_restore_member_to_channel(uuid,uuid) from public,anon;
grant execute on function public.get_my_account_activity() to authenticated;
grant execute on function public.admin_get_member_detail(uuid) to authenticated;
grant execute on function public.admin_list_member_channels(uuid) to authenticated;
grant execute on function public.admin_remove_member_from_channel(uuid,uuid,text) to authenticated;
grant execute on function public.admin_restore_member_to_channel(uuid,uuid) to authenticated;
