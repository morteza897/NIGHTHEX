alter table public.channel_posts
  add column if not exists attachment_path text,
  add column if not exists attachment_mime text,
  add column if not exists attachment_name text;

alter table public.messages
  add column if not exists attachment_path text,
  add column if not exists attachment_mime text,
  add column if not exists attachment_name text;

alter table public.channel_posts alter column body set default '';
alter table public.messages alter column body set default '';
