-- Keep administration bound to the privately appointed account in app_admins.
-- Remove the temporary ability to rename other members and expose a protected member directory.
drop function if exists public.admin_set_member_display_name(text,text);

create or replace function public.admin_list_nighthex_members()
returns table (
    user_id uuid,
    username text,
    display_name text,
    joined_at timestamptz,
    is_blocked boolean,
    block_reason text,
    is_removed_from_channel boolean
)
language plpgsql
security definer
set search_path = ''
as $$
begin
    if not exists (
        select 1 from public.app_admins a
        where a.user_id = (select auth.uid())
    ) then
        raise exception 'Administrator permission required'
            using errcode = '42501';
    end if;

    return query
    select
        p.id,
        p.username,
        p.display_name,
        p.created_at,
        coalesce(s.is_blocked, false),
        s.block_reason,
        exists (
            select 1 from private.nighthex_channel_bans b
            where b.user_id = p.id
        )
    from public.user_profiles p
    left join public.account_status s on s.user_id = p.id
    where p.id <> (select auth.uid())
    order by p.created_at desc nulls last, p.username asc;
end;
$$;

revoke all on function public.admin_list_nighthex_members() from public, anon;
grant execute on function public.admin_list_nighthex_members() to authenticated;
