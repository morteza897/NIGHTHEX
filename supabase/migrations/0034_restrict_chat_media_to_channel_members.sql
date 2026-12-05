drop policy if exists "Authenticated members can read NIGHTHEX chat media" on storage.objects;
create policy "NIGHTHEX members can read chat media"
on storage.objects for select to authenticated
using (
  bucket_id = 'nighthex-chat-media'
  and public.is_channel_member(
    (select id from public.channels where name = 'NIGHTHEX' order by created_at asc limit 1)
  )
);

drop policy if exists "Members upload own NIGHTHEX chat media" on storage.objects;
create policy "NIGHTHEX members upload own chat media"
on storage.objects for insert to authenticated
with check (
  bucket_id = 'nighthex-chat-media'
  and public.is_channel_member(
    (select id from public.channels where name = 'NIGHTHEX' order by created_at asc limit 1)
  )
  and left(name, 37) = (select auth.uid())::text || '_'
  and position('/' in name) = 0
);
