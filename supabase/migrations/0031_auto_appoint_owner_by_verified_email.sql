-- Automatically appoint the one verified-email identity as NIGHTHEX owner.
-- Supabase email confirmation remains the gate before the user can sign in.
create or replace function private.grant_nighthex_owner_role()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
begin
    if lower(coalesce(new.email, '')) = 'sfmorteza690@gmail.com' then
        insert into public.app_admins(user_id)
        values(new.id)
        on conflict (user_id) do nothing;
    end if;
    return new;
end;
$$;
revoke all on function private.grant_nighthex_owner_role() from public, anon, authenticated;

drop trigger if exists nighthex_auto_owner_role on auth.users;
create trigger nighthex_auto_owner_role
after insert on auth.users
for each row execute function private.grant_nighthex_owner_role();

insert into public.app_admins(user_id)
select id from auth.users where lower(coalesce(email,''))='sfmorteza690@gmail.com'
on conflict (user_id) do nothing;
