-- Enforce already-implemented timed suspensions at the database boundary.
create or replace function private.nighthex_impl_is_channel_suspended(target_channel uuid)
returns boolean language sql stable security definer set search_path=''
as $$
  select (select auth.uid()) is not null and exists (
    select 1 from private.nighthex_channel_suspensions s
    where s.channel_id=target_channel
      and s.user_id=(select auth.uid())
      and s.expires_at>now()
  );
$$;
revoke all on function private.nighthex_impl_is_channel_suspended(uuid) from public,anon;
grant execute on function private.nighthex_impl_is_channel_suspended(uuid) to authenticated,service_role;

drop policy if exists "Active channel members can publish posts" on public.channel_posts;
create policy "Active unsuspended channel members can publish posts"
on public.channel_posts for insert to authenticated
with check (
  private.nighthex_impl_is_account_active()
  and author_id=(select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
);

drop policy if exists "Active authors can edit channel posts" on public.channel_posts;
create policy "Active unsuspended authors can edit channel posts"
on public.channel_posts for update to authenticated
using (
  private.nighthex_impl_is_account_active()
  and author_id=(select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
)
with check (
  private.nighthex_impl_is_account_active()
  and author_id=(select auth.uid())
  and private.nighthex_impl_is_channel_member(channel_id)
  and not private.nighthex_impl_is_channel_suspended(channel_id)
);
