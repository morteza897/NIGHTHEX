-- Private per-user cloud file area. Provider quotas are deliberately not hardcoded:
-- the actual free-tier allowance must be verified before release.

insert into storage.buckets (id, name, public)
values ('nighthex-user-files', 'nighthex-user-files', false)
on conflict (id) do update
set public = false, file_size_limit = null;

-- Remove any previously configured bucket-level ceiling. Supabase project/plan
-- limits still apply and are controlled by the provider, not the app.

drop policy if exists "Members read their own NIGHTHEX files" on storage.objects;
create policy "Members read their own NIGHTHEX files"
on storage.objects for select to authenticated
using (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

drop policy if exists "Members upload their own NIGHTHEX files" on storage.objects;
create policy "Members upload their own NIGHTHEX files"
on storage.objects for insert to authenticated
with check (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

drop policy if exists "Members update their own NIGHTHEX files" on storage.objects;
create policy "Members update their own NIGHTHEX files"
on storage.objects for update to authenticated
using (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
)
with check (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);

drop policy if exists "Members delete their own NIGHTHEX files" on storage.objects;
create policy "Members delete their own NIGHTHEX files"
on storage.objects for delete to authenticated
using (
    bucket_id = 'nighthex-user-files'
    and (storage.foldername(name))[1] = (select auth.uid())::text
);
