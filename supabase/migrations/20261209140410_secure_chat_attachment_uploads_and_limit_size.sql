-- Limit chat attachments and allow only active account owners to upload to their own flat object namespace.
update storage.buckets
set file_size_limit = 52428800
where id = 'nighthex-chat-media';

drop policy if exists "NIGHTHEX members upload own chat media" on storage.objects;
drop policy if exists "Active NIGHTHEX members upload own chat media" on storage.objects;
create policy "Active NIGHTHEX members upload own chat media"
on storage.objects
for insert to authenticated
with check (
  bucket_id = 'nighthex-chat-media'
  and private.nighthex_impl_is_account_active()
  and left(name, 37) = ((select auth.uid())::text || '_')
  and position('/' in name) = 0
);
