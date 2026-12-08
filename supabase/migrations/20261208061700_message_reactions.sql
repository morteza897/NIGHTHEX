-- Per-user emoji reactions for conversation messages and channel posts.
create table if not exists public.message_reactions (
  id uuid primary key default gen_random_uuid(),
  message_type text not null check (message_type in ('conversation','channel')),
  message_id uuid not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  emoji text not null check (emoji in ('👍','❤️','😂','😮','😢','🔥','👏','🎉')),
  created_at timestamptz not null default now(),
  unique (message_type, message_id, user_id, emoji)
);
create index if not exists message_reactions_message_idx
  on public.message_reactions(message_type, message_id);
alter table public.message_reactions enable row level security;
revoke all on public.message_reactions from public, anon, authenticated;
grant select, insert, delete on public.message_reactions to authenticated;

drop policy if exists "Members can read message reactions" on public.message_reactions;
create policy "Members can read message reactions"
on public.message_reactions for select to authenticated
using (
  (message_type = 'conversation' and exists (
    select 1 from public.messages m
    where m.id = message_id and m.deleted_at is null
      and public.is_conversation_member(m.conversation_id)
  ))
  or
  (message_type = 'channel' and exists (
    select 1 from public.channel_posts p
    where p.id = message_id and p.deleted_at is null
      and public.is_channel_member(p.channel_id)
  ))
);

drop policy if exists "Members can add own message reactions" on public.message_reactions;
create policy "Members can add own message reactions"
on public.message_reactions for insert to authenticated
with check (
  user_id = (select auth.uid())
  and (
    (message_type = 'conversation' and exists (
      select 1 from public.messages m
      where m.id = message_id and m.deleted_at is null
        and public.is_conversation_member(m.conversation_id)
    ))
    or
    (message_type = 'channel' and exists (
      select 1 from public.channel_posts p
      where p.id = message_id and p.deleted_at is null
        and public.is_channel_member(p.channel_id)
    ))
  )
);

drop policy if exists "Users can remove own message reactions" on public.message_reactions;
create policy "Users can remove own message reactions"
on public.message_reactions for delete to authenticated
using (user_id = (select auth.uid()));
