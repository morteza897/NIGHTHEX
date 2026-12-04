-- Give every existing and future account a stable shareable member username.
-- A short UUID-derived suffix is unique without exposing email addresses.

update public.user_profiles
set username = 'member_' || left(replace(id::text, '-', ''), 10)
where username is null or btrim(username) = '';

alter table public.user_profiles
    alter column username set not null;

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.user_profiles (id, username, display_name)
    values (
        new.id,
        'member_' || left(replace(new.id::text, '-', ''), 10),
        coalesce(new.raw_user_meta_data ->> 'display_name', '')
    )
    on conflict (id) do nothing;
    return new;
end;
$$;
