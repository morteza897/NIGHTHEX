-- Remove all private conversations involving an account before its auth row cascades.
-- Channels owned by the account already cascade through channels.owner_id -> auth.users(id).
create or replace function private.nighthex_cleanup_user_content_before_delete()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    -- Remove entire direct/group conversations the departing account belonged to,
    -- including their messages and membership rows via ON DELETE CASCADE.
    delete from public.conversations c
    where exists (
        select 1
        from public.conversation_members cm
        where cm.conversation_id = c.id
          and cm.user_id = old.id
    );

    -- Explicitly remove channels created by the departing account.
    -- channel_posts and channel_members cascade from channels.
    delete from public.channels
    where owner_id = old.id;

    return old;
end;
$$;

revoke all on function private.nighthex_cleanup_user_content_before_delete() from public, anon, authenticated;

drop trigger if exists nighthex_cleanup_user_content_before_auth_delete on auth.users;
create trigger nighthex_cleanup_user_content_before_auth_delete
before delete on auth.users
for each row
execute function private.nighthex_cleanup_user_content_before_delete();
