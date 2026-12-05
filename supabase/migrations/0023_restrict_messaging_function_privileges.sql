-- Restrict trigger-only helpers and privileged RPCs to their intended callers.
revoke all on function public.add_channel_owner() from public, anon, authenticated;
revoke all on function public.add_conversation_creator() from public, anon, authenticated;
revoke all on function public.add_new_user_to_nighthex() from public, anon, authenticated;
revoke all on function public.admin_set_user_blocked(uuid, boolean, text) from public, anon, authenticated;
revoke all on function public.is_account_active() from anon;
revoke all on function public.is_channel_member(uuid) from anon;
revoke all on function public.is_conversation_member(uuid) from anon;
revoke all on function public.verify_nighthex_cleanup_token(text) from public, anon, authenticated;
grant execute on function public.verify_nighthex_cleanup_token(text) to service_role;
