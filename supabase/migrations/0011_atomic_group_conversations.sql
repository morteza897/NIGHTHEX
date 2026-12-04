-- Atomic group-chat creation by authenticated usernames.
create or replace function public.create_group_conversation(
    group_title text,
    member_usernames text[]
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller uuid := (select auth.uid());
    new_conversation uuid;
    member_ids uuid[];
    requested_count integer;
begin
    if caller is null or not public.is_account_active() then
        raise exception 'An active signed-in account is required'
            using errcode = '42501';
    end if;

    if coalesce(cardinality(member_usernames), 0) = 0 then
        raise exception 'Add at least one other member';
    end if;

    if cardinality(member_usernames) > 50 then
        raise exception 'A group can contain at most 50 invited usernames';
    end if;

    if length(trim(coalesce(group_title, ''))) > 60 then
        raise exception 'Group title must be 60 characters or fewer';
    end if;

    select count(distinct lower(trim(u.username)))
      into requested_count
      from unnest(member_usernames) as u(username)
     where trim(coalesce(u.username, '')) <> '';

    select array_agg(distinct p.id)
      into member_ids
      from unnest(member_usernames) as u(username)
      join public.user_profiles p
        on lower(p.username) = lower(trim(u.username))
      left join public.account_status s
        on s.user_id = p.id
     where trim(coalesce(u.username, '')) <> ''
       and coalesce(s.is_blocked, false) = false;

    if coalesce(cardinality(member_ids), 0) <> requested_count then
        raise exception 'One or more usernames are invalid or unavailable';
    end if;

    if not exists (
        select 1 from unnest(member_ids) as m(user_id)
        where m.user_id <> caller
    ) then
        raise exception 'A group needs at least one other member';
    end if;

    insert into public.conversations (kind, title, created_by)
    values ('group', coalesce(nullif(trim(group_title), ''), 'Group'), caller)
    returning id into new_conversation;

    insert into public.conversation_members (conversation_id, user_id, member_role)
    select new_conversation, m.user_id, 'member'
      from unnest(member_ids) as m(user_id)
     where m.user_id <> caller
    on conflict do nothing;

    return new_conversation;
end;
$$;

revoke all on function public.create_group_conversation(text, text[]) from public, anon;
grant execute on function public.create_group_conversation(text, text[]) to authenticated;
