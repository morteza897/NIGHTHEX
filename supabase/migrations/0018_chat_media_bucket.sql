-- Dedicated private bucket for shared NIGHTHEX chat attachments.
-- Do not place personal cloud files in this bucket: this bucket is purged daily.

create extension if not exists pg_net;

insert into storage.buckets (id, name, public, file_size_limit)
values ('nighthex-chat-media', 'nighthex-chat-media', false, null)
on conflict (id) do update set public = false, file_size_limit = null;

create policy "Authenticated members can read NIGHTHEX chat media"
on storage.objects for select to authenticated
using (bucket_id = 'nighthex-chat-media');

create policy "Members upload own NIGHTHEX chat media"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'nighthex-chat-media'
    and left(name, 37) = (select auth.uid())::text || '_'
    and position('/' in name) = 0
);

create policy "Members delete own NIGHTHEX chat media"
on storage.objects for delete to authenticated
using (
    bucket_id = 'nighthex-chat-media'
    and left(name, 37) = (select auth.uid())::text || '_'
    and position('/' in name) = 0
);
