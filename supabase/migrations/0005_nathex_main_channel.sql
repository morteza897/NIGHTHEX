-- Platform-wide NATHEX main channel.
-- This is a system channel: it has no client-owned channel row or owner account.
-- Every active authenticated member can read and publish; no private conversations are exposed.

create table if not exists public.main_channel_posts (
    id uuid primary key default gen_random_uuid(),
    author_id uuid not null references auth.users(id) on delete cascade,
    body text not null check (length(trim(body)) between 1 and 10000),
    created_at timestamptz not null default now(),
    edited_at timestamptz,
    deleted_at timestamptz
);

create index if not exists main_channel_posts_created_idx
    on public.main_channel_posts (created_at desc);

alter table public.main_channel_posts enable row level security;

drop policy if exists "Active members can read NATHEX main channel" on public.main_channel_posts;
create policy "Active members can read NATHEX main channel"
on public.main_channel_posts for select to authenticated
using (public.is_account_active() and deleted_at is null);

drop policy if exists "Active members can publish to NATHEX main channel" on public.main_channel_posts;
create policy "Active members can publish to NATHEX main channel"
on public.main_channel_posts for insert to authenticated
with check (
    public.is_account_active()
    and author_id = (select auth.uid())
    and length(trim(body)) between 1 and 10000
);

drop policy if exists "Authors can edit NATHEX main channel posts" on public.main_channel_posts;
create policy "Authors can edit NATHEX main channel posts"
on public.main_channel_posts for update to authenticated
using (
    public.is_account_active()
    and author_id = (select auth.uid())
    and deleted_at is null
)
with check (
    public.is_account_active()
    and author_id = (select auth.uid())
    and length(trim(body)) between 1 and 10000
);

grant select, insert, update on public.main_channel_posts to authenticated;
revoke all on public.main_channel_posts from anon;
