-- Keep direct conversations strictly two-party: only group owners may manage members.
drop policy if exists "Active owners can add conversation members" on public.conversation_members;
create policy "Active group owners can add conversation members"
on public.conversation_members for insert to authenticated
with check (
  private.nighthex_impl_is_account_active()
  and exists (
    select 1 from public.conversations c
    where c.id = conversation_members.conversation_id
      and c.created_by = (select auth.uid())
      and c.kind = 'group'
  )
);

drop policy if exists "Active owners or users can remove conversation members" on public.conversation_members;
create policy "Active group owners or users can remove conversation members"
on public.conversation_members for delete to authenticated
using (
  private.nighthex_impl_is_account_active()
  and (
    user_id = (select auth.uid())
    or exists (
      select 1 from public.conversations c
      where c.id = conversation_members.conversation_id
        and c.created_by = (select auth.uid())
        and c.kind = 'group'
    )
  )
);

-- Direct conversations are immutable through the client; only group owners may edit group metadata.
drop policy if exists "Active conversation owners can update conversations" on public.conversations;
create policy "Active group owners can update conversations"
on public.conversations for update to authenticated
using (
  private.nighthex_impl_is_account_active()
  and created_by = (select auth.uid())
  and kind = 'group'
)
with check (
  private.nighthex_impl_is_account_active()
  and created_by = (select auth.uid())
  and kind = 'group'
);

-- Enable row-change delivery for live message updates. RLS still governs what each user receives.
do $$
declare t text;
begin
  foreach t in array array['messages','conversation_members','conversations','channel_posts'] loop
    if not exists (
      select 1 from pg_publication_tables
      where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = t
    ) then
      execute format('alter publication supabase_realtime add table public.%I', t);
    end if;
  end loop;
end $$;
