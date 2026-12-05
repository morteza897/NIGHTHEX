-- Owner-only account blocking by public username. This changes access status,
-- never grants administrators access to private messages or files.
create or replace function public.admin_set_user_blocked_by_username(
    target_username text,
    should_block boolean,
    reason text default null
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    target_id uuid;
begin
    if not exists (
        select 1 from public.app_admins a
        where a.user_id = (select auth.uid())
    ) then
        raise exception 'Administrator permission required'
            using errcode = '42501';
    end if;

    if nullif(trim(target_username), '') is null then
        raise exception 'Username is required' using errcode = '22023';
    end if;

    select p.id into target_id
    from public.user_profiles p
    where lower(p.username) = lower(trim(target_username))
    limit 1;

    if target_id is null then
        raise exception 'Member was not found' using errcode = 'P0002';
    end if;

    perform public.admin_set_user_blocked(target_id, should_block, reason);
end;
$$;

revoke all on function public.admin_set_user_blocked_by_username(text, boolean, text)
from public, anon;
grant execute on function public.admin_set_user_blocked_by_username(text, boolean, text)
to authenticated;
