-- Create a direct conversation and both memberships atomically.
-- SECURITY DEFINER is narrowly scoped and derives the caller from auth.uid().

create or replace function public.create_direct_conversation(recipient_username text)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_id uuid := (select auth.uid());
    recipient_id uuid;
    new_conversation_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.is_account_active() then
        raise exception 'Account is suspended' using errcode = '42501';
    end if;
    if nullif(trim(recipient_username), '') is null then
        raise exception 'Username is required' using errcode = '22023';
    end if;

    select p.id into recipient_id
    from public.user_profiles p
    where lower(p.username) = lower(trim(recipient_username))
    limit 1;

    if recipient_id is null then
        raise exception 'Member was not found' using errcode = 'P0002';
    end if;
    if recipient_id = caller_id then
        raise exception 'You cannot start a chat with yourself' using errcode = '22023';
    end if;

    insert into public.conversations (kind, title, created_by)
    values ('direct', trim(recipient_username), caller_id)
    returning id into new_conversation_id;

    -- The existing creator trigger inserts the caller as owner.
    insert into public.conversation_members (conversation_id, user_id, member_role)
    values (new_conversation_id, recipient_id, 'member');

    return new_conversation_id;
end;
$$;

revoke all on function public.create_direct_conversation(text) from public, anon;
grant execute on function public.create_direct_conversation(text) to authenticated;
