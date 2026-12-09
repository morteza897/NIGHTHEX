create or replace function public.get_my_account_activity()
returns table(account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint)
language sql stable security definer set search_path=''
as $$ select * from private.nighthex_impl_get_my_account_activity(); $$;
create or replace function public.admin_get_member_detail(p_user_id uuid)
returns table(user_id uuid,username text,display_name text,account_created_at timestamptz,last_activity_at timestamptz,active_sessions bigint,messages_sent bigint,channels_joined bigint,is_blocked boolean,block_reason text)
language sql stable security definer set search_path=''
as $$ select * from private.nighthex_impl_admin_get_member_detail($1); $$;
create or replace function public.admin_list_member_channels(p_user_id uuid)
returns table(channel_id uuid,channel_name text,is_private boolean,joined_at timestamptz,member_role text,is_suspended boolean,suspension_expires_at timestamptz,suspension_reason text)
language sql security definer set search_path=''
as $$ select * from private.nighthex_impl_admin_list_member_channels($1); $$;
create or replace function public.admin_remove_member_from_channel(p_channel_id uuid,p_user_id uuid,p_reason text default null)
returns boolean language sql security definer set search_path=''
as $$ select private.nighthex_impl_admin_remove_member_from_channel($1,$2,$3); $$;
create or replace function public.admin_restore_member_to_channel(p_channel_id uuid,p_user_id uuid)
returns boolean language sql security definer set search_path=''
as $$ select private.nighthex_impl_admin_restore_member_to_channel($1,$2); $$;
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