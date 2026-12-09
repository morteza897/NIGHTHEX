-- Ensure a message can only reference an attachment uploaded under its author's UUID prefix.
drop policy if exists "Conversation members can send messages" on public.messages;
create policy "Conversation members can send messages"
on public.messages for insert to authenticated
with check (
  sender_id = (select auth.uid())
  and private.nighthex_impl_is_conversation_member(conversation_id)
  and (
    attachment_path is null
    or (
      left(attachment_path, 37) = ((select auth.uid())::text || '_')
      and position('/' in attachment_path) = 0
    )
  )
);

drop policy if exists "Authors can edit their messages" on public.messages;
create policy "Authors can edit their messages"
on public.messages for update to authenticated
using (
  sender_id = (select auth.uid())
  and private.nighthex_impl_is_conversation_member(conversation_id)
)
with check (
  sender_id = (select auth.uid())
  and private.nighthex_impl_is_conversation_member(conversation_id)
  and (
    attachment_path is null
    or (
      left(attachment_path, 37) = ((select auth.uid())::text || '_')
      and position('/' in attachment_path) = 0
    )
  )
);

drop policy if exists "Active unsuspended channel members can publish posts" on public.channel_posts;
create policy "Active unsuspended channel members can publish posts"
on public.channel_posts for insert to authenticated
with check (
  private.nighthex_impl_is_account_active()
  and author_id = (select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
  and (
    attachment_path is null
    or (
      left(attachment_path, 37) = ((select auth.uid())::text || '_')
      and position('/' in attachment_path) = 0
    )
  )
);

drop policy if exists "Active unsuspended authors can edit channel posts" on public.channel_posts;
create policy "Active unsuspended authors can edit channel posts"
on public.channel_posts for update to authenticated
using (
  private.nighthex_impl_is_account_active()
  and author_id = (select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
)
with check (
  private.nighthex_impl_is_account_active()
  and author_id = (select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
  and (
    attachment_path is null
    or (
      left(attachment_path, 37) = ((select auth.uid())::text || '_')
      and position('/' in attachment_path) = 0
    )
  )
);
