-- Invite a registered member to a channel in one authorized server-side operation.

create or replace function public.invite_to_channel(
    target_channel uuid,
    recipient_username text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $$
declare
    caller_id uuid := (select auth.uid());
    recipient_id uuid;
begin
    if caller_id is null then
        raise exception 'Authentication required' using errcode = '28000';
    end if;
    if not public.is_account_active() then
        raise exception 'Account is suspended' using errcode = '42501';
    end if;
    if target_channel is null or nullif(trim(recipient_username), '') is null then
        raise exception 'Channel and username are required' using errcode = '22023';
    end if;
    if not exists (
        select 1 from public.channels c
        where c.id = target_channel and c.owner_id = caller_id
    ) then
        raise exception 'Only the channel owner can invite members' using errcode = '42501';
    end if;

    select p.id into recipient_id
    from public.user_profiles p
    where lower(p.username) = lower(trim(recipient_username))
    limit 1;

    if recipient_id is null then
        raise exception 'Member was not found' using errcode = 'P0002';
    end if;

    insert into public.channel_members (channel_id, user_id, member_role)
    values (target_channel, recipient_id, 'member')
    on conflict (channel_id, user_id) do nothing;

    return true;
end;
$$;

revoke all on function public.invite_to_channel(uuid, text) from public, anon;
grant execute on function public.invite_to_channel(uuid, text) to authenticated;
