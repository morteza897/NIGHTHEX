-- Owner-scoped channel management: invite directory, deletion, member listing, suspension and removal.
create or replace function private.nighthex_impl_list_channel_invite_candidates(p_channel_id uuid)
returns table(user_id uuid, username text, display_name text)
language plpgsql stable security definer set search_path=''
as $$
begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 if not exists(select 1 from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid())) then raise exception 'Only the channel owner can view invite candidates' using errcode='42501'; end if;
 return query select p.id,coalesce(p.username,''),coalesce(p.display_name,'') from public.user_profiles p
 where p.id<>(select auth.uid())
 and not exists(select 1 from public.channel_members cm where cm.channel_id=p_channel_id and cm.user_id=p.id)
 and not exists(select 1 from public.account_status s where s.user_id=p.id and s.is_blocked)
 order by lower(coalesce(nullif(p.display_name,''),p.username));
end; $$;
create or replace function public.list_channel_invite_candidates(p_channel_id uuid)
returns table(user_id uuid,username text,display_name text) language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_list_channel_invite_candidates($1); $$;
revoke all on function public.list_channel_invite_candidates(uuid) from public,anon,authenticated;
grant execute on function public.list_channel_invite_candidates(uuid) to authenticated;
grant execute on function private.nighthex_impl_list_channel_invite_candidates(uuid) to authenticated,service_role;

create or replace function private.nighthex_impl_delete_owned_channel(p_channel_id uuid)
returns boolean language plpgsql volatile security definer set search_path=''
as $$ begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 delete from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid()) and c.is_private=true and lower(c.name)<>'nighthex';
 if not found then raise exception 'Channel not found or you are not its owner' using errcode='42501'; end if;
 return true;
end; $$;
create or replace function public.delete_owned_channel(p_channel_id uuid)
returns boolean language sql volatile security invoker set search_path='' as $$ select private.nighthex_impl_delete_owned_channel($1); $$;
revoke all on function public.delete_owned_channel(uuid) from public,anon,authenticated;
grant execute on function public.delete_owned_channel(uuid) to authenticated;
grant execute on function private.nighthex_impl_delete_owned_channel(uuid) to authenticated,service_role;

create or replace function private.nighthex_impl_owner_remove_channel_member(p_channel_id uuid,p_user_id uuid)
returns boolean language plpgsql volatile security definer set search_path=''
as $$ begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 if not exists(select 1 from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid())) then raise exception 'Only the channel owner can remove members' using errcode='42501'; end if;
 if p_user_id=(select auth.uid()) then raise exception 'Channel owner cannot remove themselves' using errcode='22023'; end if;
 delete from public.channel_members where channel_id=p_channel_id and user_id=p_user_id;
 return found;
end; $$;
create or replace function public.owner_remove_channel_member(p_channel_id uuid,p_user_id uuid)
returns boolean language sql volatile security invoker set search_path='' as $$ select private.nighthex_impl_owner_remove_channel_member($1,$2); $$;
revoke all on function public.owner_remove_channel_member(uuid,uuid) from public,anon,authenticated;
grant execute on function public.owner_remove_channel_member(uuid,uuid) to authenticated;
grant execute on function private.nighthex_impl_owner_remove_channel_member(uuid,uuid) to authenticated,service_role;

create or replace function private.nighthex_impl_owner_suspend_channel_member(p_channel_id uuid,p_user_id uuid,p_hours integer,p_reason text)
returns timestamptz language plpgsql volatile security definer set search_path=''
as $$ declare v_expires timestamptz; begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 if not exists(select 1 from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid())) then raise exception 'Only the channel owner can suspend members' using errcode='42501'; end if;
 if p_user_id=(select auth.uid()) then raise exception 'Channel owner cannot suspend themselves' using errcode='22023'; end if;
 if p_hours not in (1,6,12,24,72,168) then raise exception 'Invalid suspension duration' using errcode='22023'; end if;
 if char_length(trim(coalesce(p_reason,''))) not between 3 and 500 then raise exception 'A reason is required' using errcode='22023'; end if;
 if not exists(select 1 from public.channel_members where channel_id=p_channel_id and user_id=p_user_id) then raise exception 'Member is not in this channel' using errcode='P0002'; end if;
 v_expires:=now()+make_interval(hours=>p_hours);
 insert into private.nighthex_channel_suspensions(channel_id,user_id,suspended_by,reason,created_at,expires_at)
 values(p_channel_id,p_user_id,(select auth.uid()),trim(p_reason),now(),v_expires)
 on conflict(channel_id,user_id) do update set suspended_by=excluded.suspended_by,reason=excluded.reason,created_at=excluded.created_at,expires_at=excluded.expires_at;
 return v_expires;
end; $$;
create or replace function public.owner_suspend_channel_member(p_channel_id uuid,p_user_id uuid,p_hours integer,p_reason text)
returns timestamptz language sql volatile security invoker set search_path='' as $$ select private.nighthex_impl_owner_suspend_channel_member($1,$2,$3,$4); $$;
revoke all on function public.owner_suspend_channel_member(uuid,uuid,integer,text) from public,anon,authenticated;
grant execute on function public.owner_suspend_channel_member(uuid,uuid,integer,text) to authenticated;
grant execute on function private.nighthex_impl_owner_suspend_channel_member(uuid,uuid,integer,text) to authenticated,service_role;

create or replace function private.nighthex_impl_owner_list_channel_members(p_channel_id uuid)
returns table(user_id uuid,username text,display_name text,joined_at timestamptz,is_suspended boolean,expires_at timestamptz)
language plpgsql stable security definer set search_path=''
as $$ begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 if not exists(select 1 from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid())) then raise exception 'Only the channel owner can manage members' using errcode='42501'; end if;
 return query select cm.user_id,coalesce(p.username,''),coalesce(p.display_name,''),cm.joined_at,(s.expires_at>now()),s.expires_at
 from public.channel_members cm join public.user_profiles p on p.id=cm.user_id
 left join private.nighthex_channel_suspensions s on s.channel_id=cm.channel_id and s.user_id=cm.user_id
 where cm.channel_id=p_channel_id and cm.user_id<>(select auth.uid())
 order by lower(coalesce(nullif(p.display_name,''),p.username));
end; $$;
create or replace function public.owner_list_channel_members(p_channel_id uuid)
returns table(user_id uuid,username text,display_name text,joined_at timestamptz,is_suspended boolean,expires_at timestamptz)
language sql stable security invoker set search_path='' as $$ select * from private.nighthex_impl_owner_list_channel_members($1); $$;
revoke all on function public.owner_list_channel_members(uuid) from public,anon,authenticated;
grant execute on function public.owner_list_channel_members(uuid) to authenticated;
grant execute on function private.nighthex_impl_owner_list_channel_members(uuid) to authenticated,service_role;
 
create or replace function private.nighthex_impl_owner_unsuspend_channel_member(p_channel_id uuid,p_user_id uuid)
returns boolean language plpgsql volatile security definer set search_path=''
as $$ begin
 if auth.uid() is null or not public.is_account_active() then raise exception 'Active sign-in required' using errcode='42501'; end if;
 if not exists(select 1 from public.channels c where c.id=p_channel_id and c.owner_id=(select auth.uid())) then raise exception 'Only the channel owner can manage suspensions' using errcode='42501'; end if;
 delete from private.nighthex_channel_suspensions where channel_id=p_channel_id and user_id=p_user_id;
 return found;
end; $$;
create or replace function public.owner_unsuspend_channel_member(p_channel_id uuid,p_user_id uuid)
returns boolean language sql volatile security invoker set search_path='' as $$ select private.nighthex_impl_owner_unsuspend_channel_member($1,$2); $$;
revoke all on function public.owner_unsuspend_channel_member(uuid,uuid) from public,anon,authenticated;
grant execute on function public.owner_unsuspend_channel_member(uuid,uuid) to authenticated;
grant execute on function private.nighthex_impl_owner_unsuspend_channel_member(uuid,uuid) to authenticated,service_role;
