-- Match attachment reads to channel_posts SELECT access: public channel members and non-members can read public posts, while private channels remain member-only.
drop policy if exists "Chat participants can read referenced media" on storage.objects;
create policy "Chat participants can read referenced media"
on storage.objects for select to authenticated
using (
  bucket_id = 'nighthex-chat-media'
  and (
    exists (
      select 1
      from public.channel_posts cp
      join public.channels c on c.id = cp.channel_id
      where cp.attachment_path = objects.name
        and cp.deleted_at is null
        and left(objects.name, 37) = (cp.author_id::text || '_')
        and private.nighthex_impl_is_account_active()
        and not private.nighthex_impl_is_channel_suspended(cp.channel_id)
        and (
          not c.is_private
          or private.nighthex_impl_is_channel_member(cp.channel_id)
        )
    )
    or exists (
      select 1
      from public.messages m
      where m.attachment_path = objects.name
        and m.deleted_at is null
        and left(objects.name, 37) = (m.sender_id::text || '_')
        and private.nighthex_impl_is_conversation_member(m.conversation_id)
    )
  )
);
