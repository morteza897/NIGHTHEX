-- Keep NIGHTHEX cloud uploads within the Supabase Free plan's per-file ceiling.
-- Supabase Free supports a maximum upload size of 50 MB; project-wide limits still apply.
update storage.buckets
set public = false,
    file_size_limit = 52428800
where id = 'nighthex-user-files';
