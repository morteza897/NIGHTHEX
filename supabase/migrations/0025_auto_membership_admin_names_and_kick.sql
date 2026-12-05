create table if not exists private.nighthex_channel_bans (
 user_id uuid primary key references auth.users(id) on delete cascade,
 banned_by uuid not null references auth.users(id),
 reason text, created_at timestamptz not null default now()
);
revoke all on private.nighthex_channel_bans from public, anon, authenticated;
create or replace function public.ensure_main_channel_member(target_user uuid)
returns uuid language plpgsql security definer set search_path = '' as $$
declare main_id uuid;
begin
 if target_user is null then raise exception 'User is required'; end if;
 if exists(select 1 from private.nighthex_channel_bans b where b.user_id=target_user) then
  raise exception 'NIGHTHEX_CHANNEL_ACCESS_REMOVED' using errcode='42501';
 end if;
 perform pg_advisory_xact_lock(hashtextextended('nighthex-main-channel',0));
 select c.id into main_id from public.channels c where lower(c.name)='nighthex' limit 1;
 if main_id is null then
  insert into public.channels(name,description,is_private,owner_id)
  values('NIGHTHEX','Main channel for all NIGHTHEX members',true,null) returning id into main_id;
 end if;
 update public.channels set is_private=true where id=main_id;
 insert into public.channel_members(channel_id,user_id,member_role)
 values(main_id,target_user,'member')
 on conflict(channel_id,user_id) do update set member_role='member';
 return main_id;
end; $$;
revoke all on function public.ensure_main_channel_member(uuid) from public,anon,authenticated;
create or replace function public.admin_kick_nighthex_member(target_username text, reason text default null)
returns void language plpgsql security definer set search_path = '' as $$
declare target_id uuid; main_id uuid;
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 select p.id into target_id from public.user_profiles p where lower(p.username)=lower(trim(target_username)) limit 1;
 if target_id is null then raise exception 'Member was not found' using errcode='P0002'; end if;
 if target_id=(select auth.uid()) then raise exception 'Administrator cannot remove their own account'; end if;
 select c.id into main_id from public.channels c where lower(c.name)='nighthex' limit 1;
 insert into private.nighthex_channel_bans(user_id,banned_by,reason)
 values(target_id,(select auth.uid()),nullif(trim(reason),''))
 on conflict(user_id) do update set banned_by=excluded.banned_by,reason=excluded.reason,created_at=now();
 if main_id is not null then delete from public.channel_members where channel_id=main_id and user_id=target_id; end if;
end; $$;
revoke all on function public.admin_kick_nighthex_member(text,text) from public,anon;
grant execute on function public.admin_kick_nighthex_member(text,text) to authenticated;
create or replace function public.admin_set_member_display_name(target_username text,new_display_name text)
returns void language plpgsql security definer set search_path = '' as $$
declare target_id uuid;
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if new_display_name is null or length(trim(new_display_name))<1 or length(trim(new_display_name))>48 then
  raise exception 'Display name must be 1 to 48 characters' using errcode='22023';
 end if;
 select p.id into target_id from public.user_profiles p where lower(p.username)=lower(trim(target_username)) limit 1;
 if target_id is null then raise exception 'Member was not found' using errcode='P0002'; end if;
 update public.user_profiles set display_name=trim(new_display_name),updated_at=now() where id=target_id;
end; $$;
revoke all on function public.admin_set_member_display_name(text,text) from public,anon;
grant execute on function public.admin_set_member_display_name(text,text) to authenticated;
