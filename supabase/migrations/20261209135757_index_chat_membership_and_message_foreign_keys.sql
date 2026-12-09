-- Cover chat-related foreign keys used by membership, inbox, moderation and activity queries.
create index if not exists messages_sender_id_idx on public.messages(sender_id);
create index if not exists conversation_members_user_id_idx on public.conversation_members(user_id);
create index if not exists conversations_created_by_idx on public.conversations(created_by);
create index if not exists channel_posts_author_id_idx on public.channel_posts(author_id);
create index if not exists channel_members_user_id_idx on public.channel_members(user_id);
create index if not exists conversation_read_cursors_user_id_idx on public.conversation_read_cursors(user_id);
create index if not exists message_reactions_user_id_idx on public.message_reactions(user_id);
create index if not exists chat_poll_votes_user_id_idx on public.chat_poll_votes(user_id);
