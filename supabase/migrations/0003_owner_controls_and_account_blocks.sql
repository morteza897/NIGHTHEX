-- NIGHTHEX owner controls. This schema deliberately grants no access to private content.

create table if not exists public.app_admins (
    user_id uuid primary key references auth.users(id) on delete cascade,
    granted_at timestamptz not null default now()
);

create table if not exists public.account_status (
    user_id uuid primary key references auth.users(id) on delete cascade,
    is_blocked boolean not null default false,
    block_reason text,
    updated_by uuid references auth.users(id),
    updated_at timestamptz not null default now()
);

alter table public.app_admins enable row level security;
alter table public.account_status enable row level security;

revoke all on public.app_admins from anon, authenticated;
revoke all on public.account_status from anon, authenticated;

create or replace function public.is_account_active()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select not exists (
        select 1
        from public.account_status s
        where s.user_id = (select auth.uid())
          and s.is_blocked = true
    );
$$;

revoke all on function public.is_account_active() from public;
grant execute on function public.is_account_active() to authenticated;

-- Block/unblock is the only user-management action exposed to application owners.
-- The caller must be present in app_admins; the client cannot edit either table directly.
create or replace function public.admin_set_user_blocked(
    target_user_id uuid,
    should_block boolean,
    reason text default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
begin
    if not exists (
        select 1 from public.app_admins a
        where a.user_id = (select auth.uid())
    ) then
        raise exception 'Administrator permission required'
            using errcode = '42501';
    end if;

    if target_user_id = (select auth.uid()) and should_block then
        raise exception 'An administrator cannot block their own account';
    end if;

    insert into public.account_status (
        user_id, is_blocked, block_reason, updated_by, updated_at
    )
    values (
        target_user_id, should_block,
        case when should_block then nullif(reason, '') else null end,
        (select auth.uid()), now()
    )
    on conflict (user_id) do update
    set is_blocked = excluded.is_blocked,
        block_reason = excluded.block_reason,
        updated_by = excluded.updated_by,
        updated_at = now();
end;
$$;

revoke all on function public.admin_set_user_blocked(uuid, boolean, text) from public;
grant execute on function public.admin_set_user_blocked(uuid, boolean, text) to authenticated;

-- Account suspension is enforced by membership helpers and channel discovery.
create or replace function public.is_conversation_member(target_conversation uuid)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select public.is_account_active() and exists (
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
    select public.is_account_active() and exists (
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

drop policy if exists "Users can create conversations" on public.conversations;
create policy "Active users can create conversations"
on public.conversations for insert to authenticated
with check (
    public.is_account_active()
    and created_by = (select auth.uid())
);

drop policy if exists "Conversation owners can update conversations" on public.conversations;
create policy "Active conversation owners can update conversations"
on public.conversations for update to authenticated
using (public.is_account_active() and created_by = (select auth.uid()))
with check (public.is_account_active() and created_by = (select auth.uid()));

drop policy if exists "Owners can add conversation members" on public.conversation_members;
create policy "Active owners can add conversation members"
on public.conversation_members for insert to authenticated
with check (
    public.is_account_active()
    and exists (
        select 1 from public.conversations c
        where c.id = conversation_id and c.created_by = (select auth.uid())
    )
);

drop policy if exists "Owners or users can remove conversation members" on public.conversation_members;
create policy "Active owners or users can remove conversation members"
on public.conversation_members for delete to authenticated
using (
    public.is_account_active()
    and (
        user_id = (select auth.uid())
        or exists (
            select 1 from public.conversations c
            where c.id = conversation_id and c.created_by = (select auth.uid())
        )
    )
);

drop policy if exists "Users can discover public channels" on public.channels;
create policy "Active users can discover public channels"
on public.channels for select to authenticated
using (
    public.is_account_active()
    and (not is_private or public.is_channel_member(id))
);

drop policy if exists "Users can create channels" on public.channels;
create policy "Active users can create channels"
on public.channels for insert to authenticated
with check (public.is_account_active() and owner_id = (select auth.uid()));

drop policy if exists "Channel owners can update channels" on public.channels;
create policy "Active channel owners can update channels"
on public.channels for update to authenticated
using (public.is_account_active() and owner_id = (select auth.uid()))
with check (public.is_account_active() and owner_id = (select auth.uid()));

drop policy if exists "Owners invite and users join public channels" on public.channel_members;
create policy "Active owners invite and users join public channels"
on public.channel_members for insert to authenticated
with check (
    public.is_account_active()
    and exists (
        select 1 from public.channels c
        where c.id = channel_id
          and (
              c.owner_id = (select auth.uid())
              or (not c.is_private and user_id = (select auth.uid()))
          )
    )
);

drop policy if exists "Channel owners or users can leave" on public.channel_members;
create policy "Active channel owners or users can leave"
on public.channel_members for delete to authenticated
using (
    public.is_account_active()
    and (
        user_id = (select auth.uid())
        or exists (
            select 1 from public.channels c
            where c.id = channel_id and c.owner_id = (select auth.uid())
        )
    )
);

drop policy if exists "Channel members can publish posts" on public.channel_posts;
create policy "Active channel members can publish posts"
on public.channel_posts for insert to authenticated
with check (
    public.is_account_active()
    and author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
);

drop policy if exists "Authors can edit channel posts" on public.channel_posts;
create policy "Active authors can edit channel posts"
on public.channel_posts for update to authenticated
using (
    public.is_account_active()
    and author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
)
with check (
    public.is_account_active()
    and author_id = (select auth.uid())
    and public.is_channel_member(channel_id)
);


-- Suspended accounts cannot browse public channel content or user profiles.
drop policy if exists "Public channel posts and private member posts are visible" on public.channel_posts;
create policy "Active accounts can read public posts and private member posts"
on public.channel_posts for select to authenticated
using (
    public.is_account_active()
    and exists (
        select 1 from public.channels c
        where c.id = channel_id
          and (not c.is_private or public.is_channel_member(c.id))
    )
);

drop policy if exists "Users can view profiles" on public.user_profiles;
create policy "Active users can view profiles"
on public.user_profiles for select to authenticated
using (public.is_account_active());

drop policy if exists "Users can create their own profile" on public.user_profiles;
create policy "Active users can create their own profile"
on public.user_profiles for insert to authenticated
with check (public.is_account_active() and auth.uid() = id);

drop policy if exists "Users can update their own profile" on public.user_profiles;
create policy "Active users can update their own profile"
on public.user_profiles for update to authenticated
using (public.is_account_active() and auth.uid() = id)
with check (public.is_account_active() and auth.uid() = id);

-- To appoint the first owner, insert their auth.users UUID into app_admins
-- from the Supabase SQL editor (never from the Android app).
-- app_admins has no client-facing SELECT/INSERT/UPDATE/DELETE policy.
-- Even owners receive no membership bypass for private chats or channels.
