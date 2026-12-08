alter table public.messages
  add column if not exists reply_to_message_id uuid
  references public.messages(id) on delete set null;

alter table public.channel_posts
  add column if not exists reply_to_message_id uuid
  references public.channel_posts(id) on delete set null;

create index if not exists messages_reply_to_message_id_idx
  on public.messages(reply_to_message_id)
  where reply_to_message_id is not null;

create index if not exists channel_posts_reply_to_message_id_idx
  on public.channel_posts(reply_to_message_id)
  where reply_to_message_id is not null;
