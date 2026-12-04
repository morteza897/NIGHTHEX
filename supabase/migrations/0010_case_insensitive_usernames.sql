-- Usernames are case-insensitively unique for reliable member discovery.
create unique index if not exists user_profiles_username_lower_uidx
on public.user_profiles (lower(username))
where username is not null and trim(username) <> '';
