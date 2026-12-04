-- Give every account a stable, discoverable username by default.
-- Users can be offered profile editing later without relying on a UI-only fallback.

update public.user_profiles
set username = 'member_' || left(replace(id::text, '-', ''), 10)
where username is null or trim(username) = '';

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
    on conflict (id) do update
      set username = coalesce(
          nullif(trim(public.user_profiles.username), ''),
          excluded.username
      );
    return new;
end;
$$;
