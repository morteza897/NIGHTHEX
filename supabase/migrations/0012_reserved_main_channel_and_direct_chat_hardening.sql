-- Harden the reserved NATHEX system channel and direct-chat recipient checks.

-- The shared system channel has no human owner. This prevents the first
-- member who initializes it from gaining channel-owner powers.
alter table public.channels alter column owner_id drop not null;

create or replace function public.add_channel_owner()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if new.owner_id is not null then
        insert into public.channel_members (channel_id, user_id, member_role)
        values (new.id, new.owner_id, 'owner')
        on conflict do nothing;
    end if;
    return new;
end;
$$;

-- Consolidate any duplicate reserved channels created before this migration.
-- Keep the oldest channel, preserve its members and posts, and remove duplicates.
do $$
declare
    canonical_id uuid;
    duplicate record;
begin
    select id into canonical_id
    from public.channels
    where lower(name) = 'nathex'
    order by created_at, id
    limit 1;

    if canonical_id is not null then
        for duplicate in
            select id from public.channels
            where lower(name) = 'nathex' and id <> canonical_id
        loop
            insert into public.channel_members (channel_id, user_id, member_role)
            select canonical_id, user_id, 'member'
            from public.channel_members
            where channel_id = duplicate.id
            on conflict (channel_id, user_id) do update
              set member_role = 'member';

            update public.channel_posts
            set channel_id = canonical_id
            where channel_id = duplicate.id;

            delete from public.channels where id = duplicate.id;
        end loop;
    end if;
end;
$$;

-- If the earlier foundation has already been applied, normalize the shared
-- channel's ownership and membership without deleting its posts or members.
update public.channels
set owner_id = null
where lower(name) = 'nathex';

update public.channel_members cm
set member_role = 'member'
from public.channels ch
where ch.id = cm.channel_id
  and lower(ch.name) = 'nathex';

-- Exactly one reserved NATHEX channel may exist.
create unique index if not exists channels_single_nathex_uidx
on public.channels ((lower(name)))
where lower(name) = 'nathex';

-- Ordinary authenticated users may neither create nor modify the reserved
-- system channel. get_main_channel_id() remains the only client-callable
-- creation path because it is SECURITY DEFINER and checks auth.uid().
drop policy if exists "Active users can create channels" on public.channels;
create policy "Active users can create non-system channels"
on public.channels for insert to authenticated
with check (
    public.is_account_active()
    and owner_id = (select auth.uid())
    and lower(trim(name)) <> 'nathex'
);

drop policy if exists "Active channel owners can update channels" on public.channels;
create policy "Active owners can update non-system channels"
on public.channels for update to authenticated
using (
    public.is_account_active()
    and owner_id = (select auth.uid())
    and lower(name) <> 'nathex'
)
with check (
    public.is_account_active()
    and owner_id = (select auth.uid())
    and lower(name) <> 'nathex'
);

create or replace function public.get_main_channel_id()
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_id uuid := (select auth.uid());
    main_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.is_account_active() then
        raise exception 'Account is suspended' using errcode = '42501';
    end if;

    perform pg_advisory_xact_lock(hashtextextended('nighthex-main-channel', 0));

    select ch.id into main_id
    from public.channels ch
    where lower(ch.name) = 'nathex'
    limit 1;

    if main_id is null then
        insert into public.channels (name, description, is_private, owner_id)
        values ('NATHEX', 'Main channel for all NIGHTHEX members', false, null)
        returning id into main_id;
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (main_id, caller_id, 'member')
    on conflict (channel_id, user_id) do update
      set member_role = 'member';

    return main_id;
end;
$$;

revoke all on function public.get_main_channel_id() from public, anon;
grant execute on function public.get_main_channel_id() to authenticated;

-- Channel owners must not invite suspended accounts into future memberships.
create or replace function public.invite_to_channel(
    target_channel uuid,
    recipient_username text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_id uuid := (select auth.uid());
    recipient_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.is_account_active() then
        raise exception 'Account is suspended' using errcode = '42501';
    end if;
    if target_channel is null or nullif(trim(recipient_username), '') is null then
        raise exception 'Channel and username are required' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.channels c
        where c.id = target_channel and c.owner_id = caller_id
    ) then
        raise exception 'Only the channel owner can invite members' using errcode = '42501';
    end if;

    select p.id into recipient_id
    from public.user_profiles p
    where lower(p.username) = lower(trim(recipient_username))
    limit 1;

    if recipient_id is null then
        raise exception 'Member was not found' using errcode = 'P0002';
    end if;
    if exists (
        select 1 from public.account_status s
        where s.user_id = recipient_id and s.is_blocked = true
    ) then
        raise exception 'Member is unavailable' using errcode = '42501';
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (target_channel, recipient_id, 'member')
    on conflict (channel_id, user_id) do nothing;

    return true;
end;
$$;

revoke all on function public.invite_to_channel(uuid, text) from public, anon;
grant execute on function public.invite_to_channel(uuid, text) to authenticated;

-- Do not create a direct conversation with an account that is blocked.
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
      and not exists (
          select 1 from public.account_status s
          where s.user_id = p.id and s.is_blocked = true
      )
    limit 1;

    if recipient_id is null then
        raise exception 'Member was not found or is unavailable' using errcode = 'P0002';
    end if;
    if recipient_id = caller_id then
        raise exception 'You cannot start a chat with yourself' using errcode = '22023';
    end if;

    perform pg_advisory_xact_lock(
        hashtextextended(least(caller_id::text, recipient_id::text) || ':' ||
                         greatest(caller_id::text, recipient_id::text), 0)
    );

    select c.id into new_conversation_id
    from public.conversations c
    where c.kind = 'direct'
      and exists (select 1 from public.conversation_members a
                  where a.conversation_id = c.id and a.user_id = caller_id)
      and exists (select 1 from public.conversation_members b
                  where b.conversation_id = c.id and b.user_id = recipient_id)
      and (select count(*) from public.conversation_members m
           where m.conversation_id = c.id) = 2
    order by c.created_at
    limit 1;

    if new_conversation_id is not null then
        return new_conversation_id;
    end if;

    insert into public.conversations (kind, title, created_by)
    values ('direct', trim(recipient_username), caller_id)
    returning id into new_conversation_id;

    insert into public.conversation_members (conversation_id, user_id, member_role)
    values (new_conversation_id, recipient_id, 'member');

    return new_conversation_id;
end;
$$;

revoke all on function public.create_direct_conversation(text) from public, anon;
grant execute on function public.create_direct_conversation(text) to authenticated;
