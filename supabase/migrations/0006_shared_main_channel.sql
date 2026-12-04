-- Ensure one shared public NATHEX channel exists and each requesting member joins it.

create or replace function public.get_main_channel_id()
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_id uuid := (select auth.uid());
    main_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.is_account_active() then
        raise exception 'Account is suspended' using errcode = '42501';
    end if;

    perform pg_advisory_xact_lock(hashtextextended('nighthex-main-channel', 0));

    select ch.id into main_id
    from public.channels ch
    where lower(ch.name) = 'nathex'
    order by ch.created_at
    limit 1;

    if main_id is null then
        insert into public.channels (name, description, is_private, owner_id)
        values ('NATHEX', 'Main channel for all NIGHTHEX members', false, caller_id)
        returning id into main_id;
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (main_id, caller_id, 'member')
    on conflict (channel_id, user_id) do nothing;

    return main_id;
end;
$$;

revoke all on function public.get_main_channel_id() from public, anon;
grant execute on function public.get_main_channel_id() to authenticated;
