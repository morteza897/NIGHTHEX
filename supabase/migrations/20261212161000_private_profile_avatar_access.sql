-- Keep avatars private to authenticated NIGHTHEX members.
update storage.buckets
set public = false
where id = 'nighthex-avatars';

drop policy if exists "NIGHTHEX avatars are publicly readable" on storage.objects;
drop policy if exists "Active NIGHTHEX members can view avatars" on storage.objects;
create policy "Active NIGHTHEX members can view avatars"
on storage.objects for select to authenticated
using (
  bucket_id = 'nighthex-avatars'
  and (select public.is_account_active())
);
