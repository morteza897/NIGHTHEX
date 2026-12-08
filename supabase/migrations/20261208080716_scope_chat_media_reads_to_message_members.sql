-- Limit private chat media downloads to the actual conversation/channel participants.
-- A file is readable only when it is referenced by a live message and the
-- referenced message's sender/author matches the uploader encoded in the object path.
-- This prevents one channel member from reading attachments belonging to another DM.

drop policy if exists "NIGHTHEX members can read chat media" on storage.objects;
drop policy if exists "Chat participants can read referenced media" on storage.objects;

create policy "Chat participants can read referenced media"
on storage.objects
for select
to authenticated
using (
  bucket_id = 'nighthex-chat-media'
  and (
    exists (
      select 1
      from public.channel_posts cp
      where cp.attachment_path = storage.objects.name
        and cp.deleted_at is null
        and left(storage.objects.name, 37) = cp.author_id::text || '_'
        and private.nighthex_impl_is_channel_member(cp.channel_id)
    )
    or exists (
      select 1
      from public.messages m
      where m.attachment_path = storage.objects.name
        and m.deleted_at is null
        and left(storage.objects.name, 37) = m.sender_id::text || '_'
        and private.nighthex_impl_is_conversation_member(m.conversation_id)
    )
  )
);
