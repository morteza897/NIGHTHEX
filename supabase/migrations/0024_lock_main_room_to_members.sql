-- The single NIGHTHEX room is shared by all members, not publicly readable
-- by any arbitrary authenticated account. Membership is provisioned on signup
-- and re-ensured by get_main_channel_id().
update public.channels
set is_private = true
where lower(name) = 'nighthex';

create or replace function public.ensure_main_channel_member(target_user uuid)
returns uuid
language plpgsql
security definer
set search_path = ''
as $function$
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
        values ('NIGHTHEX', 'Main channel for all NIGHTHEX members', true, null)
        returning id into main_id;
    else
        update public.channels
        set is_private = true
        where id = main_id and is_private = false;
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (main_id, target_user, 'member')
    on conflict (channel_id, user_id) do update
      set member_role = 'member';

    return main_id;
end;
$function$;

revoke all on function public.ensure_main_channel_member(uuid) from public, anon, authenticated;
