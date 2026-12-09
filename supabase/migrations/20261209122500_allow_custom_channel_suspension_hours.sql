create or replace function private.nighthex_impl_admin_suspend_channel_member(p_channel_id uuid,p_username text,p_hours integer,p_reason text)
returns timestamptz language plpgsql security definer set search_path=''
as $$
declare v_user_id uuid; v_expires timestamptz;
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if p_hours is null or p_hours not between 1 and 8760 then
  raise exception 'Suspension duration must be between 1 and 8760 hours' using errcode='22023';
 end if;
 if char_length(trim(coalesce(p_reason,''))) not between 3 and 500 then
  raise exception 'A reason is required' using errcode='22023';
 end if;
 select id into v_user_id from public.user_profiles where lower(username)=lower(trim(p_username)) limit 1;
 if v_user_id is null then raise exception 'Member not found' using errcode='P0002'; end if;
 if v_user_id=(select auth.uid()) then raise exception 'Administrator cannot suspend own account' using errcode='42501'; end if;
 if not exists(select 1 from public.channel_members where channel_id=p_channel_id and user_id=v_user_id) then
  raise exception 'Member is not in this channel' using errcode='P0002';
 end if;
 if exists(select 1 from public.app_admins where user_id=v_user_id) then
  raise exception 'Cannot suspend an administrator' using errcode='42501';
 end if;
 v_expires:=now()+make_interval(hours=>p_hours);
 insert into private.nighthex_channel_suspensions(channel_id,user_id,suspended_by,reason,created_at,expires_at)
 values(p_channel_id,v_user_id,(select auth.uid()),trim(p_reason),now(),v_expires)
 on conflict(channel_id,user_id) do update set suspended_by=excluded.suspended_by,reason=excluded.reason,created_at=excluded.created_at,expires_at=excluded.expires_at;
 delete from public.nighthex_push_tokens where user_id=v_user_id;
 return v_expires;
end $$;