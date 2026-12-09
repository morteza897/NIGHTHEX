-- A timed suspension must block reading and discovering even public channels.
drop policy if exists "Active accounts can read public posts and private member posts" on public.channel_posts;
create policy "Active unsuspended accounts can read public posts and private member posts"
on public.channel_posts
for select
to authenticated
using (
  private.nighthex_impl_is_account_active()
  and not private.nighthex_impl_is_channel_suspended(channel_id)
  and exists (
    select 1 from public.channels c
    where c.id=channel_posts.channel_id
      and ((not c.is_private) or private.nighthex_impl_is_channel_member(c.id))
  )
);

drop policy if exists "Active users can discover public channels" on public.channels;
create policy "Active unsuspended users can discover public channels"
on public.channels
for select
to authenticated
using (
  private.nighthex_impl_is_account_active()
  and not private.nighthex_impl_is_channel_suspended(id)
  and ((not is_private) or private.nighthex_impl_is_channel_member(id))
);
