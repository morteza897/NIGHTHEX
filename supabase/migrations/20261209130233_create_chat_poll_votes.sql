create table if not exists public.chat_poll_votes (
    id uuid primary key default gen_random_uuid(),
    message_type text not null check (message_type in ('channel', 'conversation')),
    message_id uuid not null,
    user_id uuid not null references auth.users(id) on delete cascade,
    option_index integer not null check (option_index between 0 and 7),
    created_at timestamptz not null default now(),
    constraint chat_poll_votes_one_vote_per_user unique (message_type, message_id, user_id)
);

create index if not exists chat_poll_votes_message_idx
    on public.chat_poll_votes (message_type, message_id);

alter table public.chat_poll_votes enable row level security;

grant select, insert, update on public.chat_poll_votes to authenticated;

create policy "Poll members can read votes"
on public.chat_poll_votes
for select
to authenticated
using (
    (message_type = 'conversation' and exists (
        select 1 from public.messages m
        where m.id = chat_poll_votes.message_id
          and m.deleted_at is null
          and m.body like 'NIGHTHEX_POLL:%'
          and private.nighthex_impl_is_conversation_member(m.conversation_id)
    ))
    or
    (message_type = 'channel' and exists (
        select 1 from public.channel_posts p
        where p.id = chat_poll_votes.message_id
          and p.deleted_at is null
          and p.body like 'NIGHTHEX_POLL:%'
          and private.nighthex_impl_is_channel_member(p.channel_id)
          and not private.nighthex_impl_is_channel_suspended(p.channel_id)
    ))
);

create policy "Active poll members can cast own vote"
on public.chat_poll_votes
for insert
to authenticated
with check (
    user_id = (select auth.uid())
    and option_index between 0 and 7
    and private.nighthex_impl_is_account_active()
    and (
        (message_type = 'conversation' and exists (
            select 1 from public.messages m
            where m.id = chat_poll_votes.message_id
              and m.deleted_at is null
              and m.body like 'NIGHTHEX_POLL:%'
              and private.nighthex_impl_is_conversation_member(m.conversation_id)
        ))
        or
        (message_type = 'channel' and exists (
            select 1 from public.channel_posts p
            where p.id = chat_poll_votes.message_id
              and p.deleted_at is null
              and p.body like 'NIGHTHEX_POLL:%'
              and private.nighthex_impl_is_channel_member(p.channel_id)
              and not private.nighthex_impl_is_channel_suspended(p.channel_id)
        ))
    )
);

create policy "Users can change own poll vote"
on public.chat_poll_votes
for update
to authenticated
using (user_id = (select auth.uid()))
with check (
    user_id = (select auth.uid())
    and option_index between 0 and 7
    and private.nighthex_impl_is_account_active()
    and (
        (message_type = 'conversation' and exists (
            select 1 from public.messages m
            where m.id = chat_poll_votes.message_id
              and m.deleted_at is null
              and m.body like 'NIGHTHEX_POLL:%'
              and private.nighthex_impl_is_conversation_member(m.conversation_id)
        ))
        or
        (message_type = 'channel' and exists (
            select 1 from public.channel_posts p
            where p.id = chat_poll_votes.message_id
              and p.deleted_at is null
              and p.body like 'NIGHTHEX_POLL:%'
              and private.nighthex_impl_is_channel_member(p.channel_id)
              and not private.nighthex_impl_is_channel_suspended(p.channel_id)
        ))
    )
);
