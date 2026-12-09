create or replace function private.nighthex_impl_admin_list_member_channel_options(p_user_id uuid)
returns table(channel_id uuid,channel_name text,is_private boolean,joined_at timestamptz,member_role text,is_member boolean,is_suspended boolean,suspension_expires_at timestamptz,suspension_reason text)
language plpgsql stable security definer set search_path=''
as $$
begin
 if (select auth.uid()) is null or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 return query
 select c.id,c.name,c.is_private,cm.joined_at,cm.member_role,(cm.user_id is not null),
        (s.user_id is not null and s.expires_at>now()),s.expires_at,s.reason
 from public.channels c
 left join public.channel_members cm on cm.channel_id=c.id and cm.user_id=p_user_id
 left join private.nighthex_channel_suspensions s on s.channel_id=c.id and s.user_id=p_user_id
 order by c.created_at asc;
end $$;
create or replace function public.admin_list_member_channel_options(p_user_id uuid)
returns table(channel_id uuid,channel_name text,is_private boolean,joined_at timestamptz,member_role text,is_member boolean,is_suspended boolean,suspension_expires_at timestamptz,suspension_reason text)
language sql security definer set search_path=''
as $$ select * from private.nighthex_impl_admin_list_member_channel_options($1); $$;
revoke all on function private.nighthex_impl_admin_list_member_channel_options(uuid) from public,anon,authenticated;
revoke all on function public.admin_list_member_channel_options(uuid) from public,anon;
grant execute on function public.admin_list_member_channel_options(uuid) to authenticated;