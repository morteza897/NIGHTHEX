-- Move the remaining callable SECURITY DEFINER business functions behind
-- SECURITY INVOKER public RPC facades. Trigger-only/event-trigger functions remain
-- in public with EXECUTE revoked from API roles.
grant usage on schema private to authenticated,service_role;

alter function public.admin_set_user_blocked(uuid,boolean,text) set schema private;
alter function private.admin_set_user_blocked(uuid,boolean,text) rename to nighthex_impl_admin_set_user_blocked;
create function public.admin_set_user_blocked(target_user_id uuid,should_block boolean,reason text default null)
returns void language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_admin_set_user_blocked($1,$2,$3); $$;
revoke all on function public.admin_set_user_blocked(uuid,boolean,text) from public,anon,authenticated;
grant execute on function public.admin_set_user_blocked(uuid,boolean,text) to authenticated;
grant execute on function private.nighthex_impl_admin_set_user_blocked(uuid,boolean,text) to authenticated,service_role;

alter function public.create_group_conversation(text,text[]) set schema private;
alter function private.create_group_conversation(text,text[]) rename to nighthex_impl_create_group_conversation;
create function public.create_group_conversation(group_title text,member_usernames text[])
returns uuid language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_create_group_conversation($1,$2); $$;
revoke all on function public.create_group_conversation(text,text[]) from public,anon,authenticated;
grant execute on function public.create_group_conversation(text,text[]) to authenticated;
grant execute on function private.nighthex_impl_create_group_conversation(text,text[]) to authenticated,service_role;

alter function public.invite_to_channel(uuid,text) set schema private;
alter function private.invite_to_channel(uuid,text) rename to nighthex_impl_invite_to_channel;
create function public.invite_to_channel(target_channel uuid,recipient_username text)
returns boolean language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_invite_to_channel($1,$2); $$;
revoke all on function public.invite_to_channel(uuid,text) from public,anon,authenticated;
grant execute on function public.invite_to_channel(uuid,text) to authenticated;
grant execute on function private.nighthex_impl_invite_to_channel(uuid,text) to authenticated,service_role;

alter function public.ensure_main_channel_member(uuid) set schema private;
alter function private.ensure_main_channel_member(uuid) rename to nighthex_impl_ensure_main_channel_member;
revoke all on function private.nighthex_impl_ensure_main_channel_member(uuid) from public,anon,authenticated;
create or replace function public.add_new_user_to_nighthex()
returns trigger language plpgsql security definer set search_path=''
as $$
begin
  perform private.nighthex_impl_ensure_main_channel_member(new.id);
  return new;
end;
$$;

alter function public.verify_nighthex_cleanup_token(text) set schema private;
alter function private.verify_nighthex_cleanup_token(text) rename to nighthex_impl_verify_nighthex_cleanup_token;
create function public.verify_nighthex_cleanup_token(p_token text)
returns boolean language sql stable security invoker set search_path=''
as $$ select private.nighthex_impl_verify_nighthex_cleanup_token($1); $$;
revoke all on function public.verify_nighthex_cleanup_token(text) from public,anon,authenticated;
grant execute on function public.verify_nighthex_cleanup_token(text) to service_role;
revoke all on function private.nighthex_impl_verify_nighthex_cleanup_token(text) from public,anon,authenticated;
grant execute on function private.nighthex_impl_verify_nighthex_cleanup_token(text) to service_role;

alter function public.verify_nighthex_push_dispatch_token(text) set schema private;
alter function private.verify_nighthex_push_dispatch_token(text) rename to nighthex_impl_verify_nighthex_push_dispatch_token;
create function public.verify_nighthex_push_dispatch_token(p_token text)
returns boolean language sql stable security invoker set search_path=''
as $$ select private.nighthex_impl_verify_nighthex_push_dispatch_token($1); $$;
revoke all on function public.verify_nighthex_push_dispatch_token(text) from public,anon,authenticated;
grant execute on function public.verify_nighthex_push_dispatch_token(text) to service_role;
revoke all on function private.nighthex_impl_verify_nighthex_push_dispatch_token(text) from public,anon,authenticated;
grant execute on function private.nighthex_impl_verify_nighthex_push_dispatch_token(text) to service_role;
