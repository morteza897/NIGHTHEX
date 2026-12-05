-- Restrict every NIGHTHEX administration surface to the one approved owner email.
create or replace function public.get_my_account_access()
returns table(is_blocked boolean, block_reason text, is_admin boolean)
language sql stable security definer set search_path = ''
as $$
    select
        coalesce(s.is_blocked, false),
        s.block_reason,
        (
            lower(coalesce((select auth.jwt() ->> 'email'), '')) = 'sfmorteza690@gmail.com'
            and exists (
                select 1 from public.app_admins a
                where a.user_id = (select auth.uid())
            )
        )
    from (select 1) seed
    left join public.account_status s on s.user_id = (select auth.uid());
$$;

create or replace function public.admin_set_user_blocked_by_username(
    target_username text, should_block boolean, reason text default null
)
returns void language plpgsql security definer set search_path = ''
as $$
declare target_id uuid;
begin
    if lower(coalesce((select auth.jwt() ->> 'email'), '')) <> 'sfmorteza690@gmail.com'
       or not exists (select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
        raise exception 'Administrator permission required' using errcode='42501';
    end if;
    if nullif(trim(target_username), '') is null then
        raise exception 'Username is required' using errcode='22023';
    end if;
    select p.id into target_id from public.user_profiles p
    where lower(p.username)=lower(trim(target_username)) limit 1;
    if target_id is null then raise exception 'Member was not found' using errcode='P0002'; end if;
    perform public.admin_set_user_blocked(target_id, should_block, reason);
end;
$$;
revoke all on function public.admin_set_user_blocked_by_username(text,boolean,text) from public,anon;
grant execute on function public.admin_set_user_blocked_by_username(text,boolean,text) to authenticated;

create or replace function public.admin_kick_nighthex_member(target_username text, reason text default null)
returns void language plpgsql security definer set search_path = ''
as $$
declare target_id uuid; main_id uuid;
begin
 if lower(coalesce((select auth.jwt() ->> 'email'), '')) <> 'sfmorteza690@gmail.com'
    or not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
  raise exception 'Administrator permission required' using errcode='42501';
 end if;
 select p.id into target_id from public.user_profiles p where lower(p.username)=lower(trim(target_username)) limit 1;
 if target_id is null then raise exception 'Member was not found' using errcode='P0002'; end if;
 if target_id=(select auth.uid()) then raise exception 'Administrator cannot remove their own account'; end if;
 select c.id into main_id from public.channels c where lower(c.name)='nighthex' limit 1;
 insert into private.nighthex_channel_bans(user_id,banned_by,reason)
 values(target_id,(select auth.uid()),nullif(trim(reason),''))
 on conflict(user_id) do update set banned_by=excluded.banned_by,reason=excluded.reason,created_at=now();
 if main_id is not null then delete from public.channel_members where channel_id=main_id and user_id=target_id; end if;
end;
$$;
revoke all on function public.admin_kick_nighthex_member(text,text) from public,anon;
grant execute on function public.admin_kick_nighthex_member(text,text) to authenticated;

create or replace function public.admin_list_nighthex_members()
returns table (
    user_id uuid, username text, display_name text, joined_at timestamptz,
    is_blocked boolean, block_reason text, is_removed_from_channel boolean
)
language plpgsql security definer set search_path = ''
as $$
begin
    if lower(coalesce((select auth.jwt() ->> 'email'), '')) <> 'sfmorteza690@gmail.com'
       or not exists (select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
        raise exception 'Administrator permission required' using errcode='42501';
    end if;
    return query
    select p.id,p.username,p.display_name,p.created_at,
           coalesce(s.is_blocked,false),s.block_reason,
           exists(select 1 from private.nighthex_channel_bans b where b.user_id=p.id)
    from public.user_profiles p
    left join public.account_status s on s.user_id=p.id
    where p.id <> (select auth.uid())
    order by p.created_at desc nulls last,p.username asc;
end;
$$;
revoke all on function public.admin_list_nighthex_members() from public,anon;
grant execute on function public.admin_list_nighthex_members() to authenticated;
