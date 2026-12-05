-- NIGHTHEX single-room launch policy and server-side owner bootstrap.
-- Never store a user's password in migrations, source code, or the Android app.

-- Rename the existing singleton channel to the final product name.
update public.channels
set name = 'NIGHTHEX',
    description = 'Main channel for all NIGHTHEX members',
    owner_id = null
where lower(name) in ('nathex', 'nighthex');

-- Keep the singleton name unique regardless of letter casing.
drop index if exists public.channels_single_nathex_uidx;
create unique index if not exists channels_single_nighthex_uidx
on public.channels ((lower(name)))
where lower(name) = 'nighthex';

-- Only the system-created NIGHTHEX room is available to members.
drop policy if exists "Active users can create non-system channels" on public.channels;
drop policy if exists "Active owners can update non-system channels" on public.channels;
drop policy if exists "Active owners invite and users join public channels" on public.channel_members;
drop policy if exists "Owners invite and users join public channels" on public.channel_members;
drop policy if exists "Active users can create conversations" on public.conversations;
drop policy if exists "Users can create conversations" on public.conversations;

-- Existing direct/group chat RPCs are disabled for the single-room product scope.
revoke all on function public.create_direct_conversation(text) from public, anon, authenticated;
revoke all on function public.create_group_conversation(text, text[]) from public, anon, authenticated;
revoke all on function public.invite_to_channel(uuid, text) from public, anon, authenticated;

create or replace function public.ensure_main_channel_member(target_user uuid)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    main_id uuid;
begin
    if target_user is null then
        raise exception 'User is required';
    end if;

    perform pg_advisory_xact_lock(hashtextextended('nighthex-main-channel', 0));

    select c.id into main_id
    from public.channels c
    where lower(c.name) = 'nighthex'
    limit 1;

    if main_id is null then
        insert into public.channels (name, description, is_private, owner_id)
        values ('NIGHTHEX', 'Main channel for all NIGHTHEX members', false, null)
        returning id into main_id;
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (main_id, target_user, 'member')
    on conflict (channel_id, user_id) do update
      set member_role = 'member';

    return main_id;
end;
$$;

revoke all on function public.ensure_main_channel_member(uuid) from public, anon, authenticated;

create or replace function public.add_new_user_to_nighthex()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    perform public.ensure_main_channel_member(new.id);
    return new;
end;
$$;

drop trigger if exists on_auth_user_join_nighthex on auth.users;
create trigger on_auth_user_join_nighthex
after insert on auth.users
for each row execute procedure public.add_new_user_to_nighthex();

create or replace function public.get_main_channel_id()
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
begin
    if auth.uid() is null or not public.is_account_active() then
        raise exception 'An active signed-in account is required'
            using errcode = '42501';
    end if;
    return public.ensure_main_channel_member(auth.uid());
end;
$$;

revoke all on function public.get_main_channel_id() from public, anon;
grant execute on function public.get_main_channel_id() to authenticated;

-- The owner is granted by verified account email on the server only.
-- No password is stored or compared here.
create or replace function public.bootstrap_nighthex_owner()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if lower(coalesce(new.email, '')) = 'sfmorteza690@gmail.com' then
        insert into public.app_admins (user_id)
        values (new.id)
        on conflict (user_id) do nothing;
    end if;
    return new;
end;
$$;

drop trigger if exists on_auth_user_bootstrap_nighthex_owner on auth.users;
create trigger on_auth_user_bootstrap_nighthex_owner
after insert or update of email on auth.users
for each row execute procedure public.bootstrap_nighthex_owner();

insert into public.app_admins (user_id)
select id from auth.users
where lower(email) = 'sfmorteza690@gmail.com'
on conflict (user_id) do nothing;

-- Safe, minimal account gate information for the signed-in user only.
create or replace function public.get_my_account_access()
returns table(is_blocked boolean, block_reason text, is_admin boolean)
language sql
stable
security definer
set search_path = ''
as $$
    select
        coalesce(s.is_blocked, false),
        s.block_reason,
        exists (
            select 1 from public.app_admins a
            where a.user_id = (select auth.uid())
        )
    from (select 1) seed
    left join public.account_status s
      on s.user_id = (select auth.uid());
$$;

revoke all on function public.get_my_account_access() from public, anon;
grant execute on function public.get_my_account_access() to authenticated;
