create table if not exists public.user_profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    username text unique,
    display_name text not null default '',
    avatar_url text,
    bio text not null default '',
    language text not null default 'fa'
        check (language in ('fa', 'en')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

alter table public.user_profiles enable row level security;

drop policy if exists "Users can view profiles" on public.user_profiles;
create policy "Users can view profiles" on public.user_profiles
for select to authenticated using (true);

drop policy if exists "Users can create their own profile" on public.user_profiles;
create policy "Users can create their own profile" on public.user_profiles
for insert to authenticated with check (auth.uid() = id);

drop policy if exists "Users can update their own profile" on public.user_profiles;
create policy "Users can update their own profile" on public.user_profiles
for update to authenticated using (auth.uid() = id)
with check (auth.uid() = id);

create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    insert into public.user_profiles (id, display_name)
    values (
        new.id,
        coalesce(new.raw_user_meta_data ->> 'display_name', '')
    )
    on conflict (id) do nothing;
    return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
after insert on auth.users
for each row execute procedure public.handle_new_user();
