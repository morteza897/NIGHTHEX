-- NIGHTHEX messaging foundation.
-- Private conversations and private channels are visible only to their members.
-- No administrator bypass is defined for message or private-channel content.

create extension if not exists pgcrypto;

create table if not exists public.conversations (
    id uuid primary key default gen_random_uuid(),
    kind text not null check (kind in ('direct', 'group')),
    title text not null default '',
    created_by uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now()
);

create table if not exists public.conversation_members (
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    member_role text not null default 'member'
        check (member_role in ('owner', 'admin', 'member')),
    joined_at timestamptz not null default now(),
    primary key (conversation_id, user_id)
);

create table if not exists public.messages (
    id uuid primary key default gen_random_uuid(),
    conversation_id uuid not null references public.conversations(id) on delete cascade,
    sender_id uuid not null references auth.users(id) on delete cascade,
    body text not null,
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz
);

create index if not exists messages_conversation_created_idx
    on public.messages (conversation_id, created_at desc);

create table if not exists public.channels (
    id uuid primary key default gen_random_uuid(),
    name text not null,
    description text not null default '',
    is_private boolean not null default false,
    owner_id uuid not null references auth.users(id) on delete cascade,
    created_at timestamptz not null default now()
);

create table if not exists public.channel_members (
    channel_id uuid not null references public.channels(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    member_role text not null default 'member'
        check (member_role in ('owner', 'admin', 'member')),
    joined_at timestamptz not null default now(),
    primary key (channel_id, user_id)
);

create table if not exists public.channel_posts (
    id uuid primary key default gen_random_uuid(),
    channel_id uuid not null references public.channels(id) on delete cascade,
    author_id uuid not null references auth.users(id) on delete cascade,
    body text not null,
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz
);

create index if not exists channel_posts_channel_created_idx
    on public.channel_posts (channel_id, created_at desc);

-- Security-definer membership checks avoid recursive RLS policy evaluation.
create or replace function public.is_conversation_member(target_conversation uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.conversation_members cm
        where cm.conversation_id = target_conversation
          and cm.user_id = (select auth.uid())
    );
$$;

create or replace function public.is_channel_member(target_channel uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.channel_members cm
        where cm.channel_id = target_channel
          and cm.user_id = (select auth.uid())
    );
$$;

revoke all on function public.is_conversation_member(uuid) from public;
revoke all on function public.is_channel_member(uuid) from public;
grant execute on function public.is_conversation_member(uuid) to authenticated;
grant execute on function public.is_channel_member(uuid) to authenticated;

create or replace function public.add_conversation_creator()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.conversation_members (conversation_id, user_id, member_role)
    values (new.id, new.created_by, 'owner')
    on conflict do nothing;
    return new;
end;
$$;

drop trigger if exists on_conversation_created on public.conversations;
create trigger on_conversation_created
after insert on public.conversations
for each row execute procedure public.add_conversation_creator();

create or replace function public.add_channel_owner()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.channel_members (channel_id, user_id, member_role)
    values (new.id, new.owner_id, 'owner')
    on conflict do nothing;
    return new;
end;
$$;

drop trigger if exists on_channel_created on public.channels;
create trigger on_channel_created
after insert on public.channels
for each row execute procedure public.add_channel_owner();

alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.messages enable row level security;
alter table public.channels enable row level security;
alter table public.channel_members enable row level security;
alter table public.channel_posts enable row level security;

drop policy if exists "Conversation members can view conversations" on public.conversations;
create policy "Conversation members can view conversations"
on public.conversations for select to authenticated
using (public.is_conversation_member(id));

drop policy if exists "Users can create conversations" on public.conversations;
create policy "Users can create conversations"
on public.conversations for insert to authenticated
with check (created_by = (select auth.uid()));

drop policy if exists "Conversation owners can update conversations" on public.conversations;
create policy "Conversation owners can update conversations"
on public.conversations for update to authenticated
using (created_by = (select auth.uid()))
with check (created_by = (select auth.uid()));

drop policy if exists "Conversation members can view membership" on public.conversation_members;
create policy "Conversation members can view membership"
on public.conversation_members for select to authenticated
using (public.is_conversation_member(conversation_id));

drop policy if exists "Owners can add conversation members" on public.conversation_members;
create policy "Owners can add conversation members"
on public.conversation_members for insert to authenticated
with check (
    user_id = (select auth.uid())
    or exists (
        select 1 from public.conversations c
        where c.id = conversation_id and c.created_by = (select auth.uid())
    )
);

drop policy if exists "Owners or users can remove conversation members" on public.conversation_members;
create policy "Owners or users can remove conversation members"
on public.conversation_members for delete to authenticated
using (
    user_id = (select auth.uid())
    or exists (
        select 1 from public.conversations c
        where c.id = conversation_id and c.created_by = (select auth.uid())
    )
);

drop policy if exists "Conversation members can read messages" on public.messages;
create policy "Conversation members can read messages"
on public.messages for select to authenticated
using (public.is_conversation_member(conversation_id));

drop policy if exists "Conversation members can send messages" on public.messages;
create policy "Conversation members can send messages"
on public.messages for insert to authenticated
with check (
    sender_id = (select auth.uid())
    and public.is_conversation_member(conversation_id)
);

drop policy if exists "Authors can edit their messages" on public.messages;
create policy "Authors can edit their messages"
on public.messages for update to authenticated
using (
    sender_id = (select auth.uid())
    and public.is_conversation_member(conversation_id)
)
with check (
    sender_id = (select auth.uid())
    and public.is_conversation_member(conversation_id)
);

drop policy if exists "Users can discover public channels" on public.channels;
create policy "Users can discover public channels"
on public.channels for select to authenticated
using (not is_private or public.is_channel_member(id));

drop policy if exists "Users can create channels" on public.channels;
create policy "Users can create channels"
on public.channels for insert to authenticated
with check (owner_id = (select auth.uid()));

drop policy if exists "Channel owners can update channels" on public.channels;
create policy "Channel owners can update channels"
on public.channels for update to authenticated
using (owner_id = (select auth.uid()))
with check (owner_id = (select auth.uid()));

drop policy if exists "Channel members can view membership" on public.channel_members;
create policy "Channel members can view membership"
on public.channel_members for select to authenticated
using (
    user_id = (select auth.uid())
    or public.is_channel_member(channel_id)
);

drop policy if exists "Owners invite and users join public channels" on public.channel_members;
create policy "Owners invite and users join public channels"
on public.channel_members for insert to authenticated
with check (
    exists (
        select 1 from public.channels c
        where c.id = channel_id
          and (
              c.owner_id = (select auth.uid())
              or (not c.is_private and user_id = (select auth.uid()))
          )
    )
);

drop policy if exists "Channel owners or users can leave" on public.channel_members;
create policy "Channel owners or users can leave"
on public.channel_members for delete to authenticated
using (
    user_id = (select auth.uid())
    or exists (
        select 1 from public.channels c
        where c.id = channel_id and c.owner_id = (select auth.uid())
    )
);

drop policy if exists "Public channel posts and private member posts are visible" on public.channel_posts;
create policy "Public channel posts and private member posts are visible"
on public.channel_posts for select to authenticated
using (
    exists (
        select 1 from public.channels c
        where c.id = channel_id
          and (not c.is_private or public.is_channel_member(c.id))
    )
);

drop policy if exists "Channel members can publish posts" on public.channel_posts;
create policy "Channel members can publish posts"
on public.channel_posts for insert to authenticated
with check (
    author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
);

drop policy if exists "Authors can edit channel posts" on public.channel_posts;
create policy "Authors can edit channel posts"
on public.channel_posts for update to authenticated
using (
    author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
)
with check (
    author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
);

-- These tables intentionally have no owner/admin read bypass.
-- Global administrators must never receive access to private message bodies
-- or private channel posts merely because they administer the application.
