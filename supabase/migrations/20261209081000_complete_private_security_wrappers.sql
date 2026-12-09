-- Complete the private implementation pattern for the remaining authenticated
-- SECURITY DEFINER RPCs. Preserve the public RPC contract as SECURITY INVOKER.
grant usage on schema private to authenticated, service_role;

alter function public.create_direct_conversation(text) set schema private;
alter function private.create_direct_conversation(text) rename to nighthex_impl_create_direct_conversation;

create function public.create_direct_conversation(recipient_username text)
returns uuid
language sql
volatile
security invoker
set search_path = ''
as $$
  select private.nighthex_impl_create_direct_conversation(recipient_username);
$$;

revoke all on function public.create_direct_conversation(text) from public, anon, authenticated;
grant execute on function public.create_direct_conversation(text) to authenticated, service_role;
grant execute on function private.nighthex_impl_create_direct_conversation(text) to authenticated, service_role;

alter function public.get_conversation_unread_counts() set schema private;
alter function private.get_conversation_unread_counts() rename to nighthex_impl_get_conversation_unread_counts;

create function public.get_conversation_unread_counts()
returns table(conversation_id uuid, unread_count bigint)
language sql
stable
security invoker
set search_path = ''
as $$
  select * from private.nighthex_impl_get_conversation_unread_counts();
$$;

revoke all on function public.get_conversation_unread_counts() from public, anon, authenticated;
grant execute on function public.get_conversation_unread_counts() to authenticated, service_role;
grant execute on function private.nighthex_impl_get_conversation_unread_counts() to authenticated, service_role;

alter function public.mark_conversation_read(uuid) set schema private;
alter function private.mark_conversation_read(uuid) rename to nighthex_impl_mark_conversation_read;

create function public.mark_conversation_read(p_conversation_id uuid)
returns timestamptz
language sql
volatile
security invoker
set search_path = ''
as $$
  select private.nighthex_impl_mark_conversation_read(p_conversation_id);
$$;

revoke all on function public.mark_conversation_read(uuid) from public, anon, authenticated;
grant execute on function public.mark_conversation_read(uuid) to authenticated, service_role;
grant execute on function private.nighthex_impl_mark_conversation_read(uuid) to authenticated, service_role;

-- Explicitly remove default/public access from private implementation functions.
revoke all on all functions in schema private from public, anon;
