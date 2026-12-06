create or replace function private.nighthex_impl_create_channel(
    p_name text,
    p_description text default '',
    p_is_private boolean default true
)
returns uuid
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := auth.uid();
    v_channel_id uuid;
    v_name text := btrim(coalesce(p_name, ''));
    v_description text := btrim(coalesce(p_description, ''));
begin
    if v_user_id is null then
        raise exception 'Authentication required';
    end if;
    if not private.nighthex_impl_is_account_active() then
        raise exception 'Active account required';
    end if;
    if length(v_name) < 2 or length(v_name) > 48 then
        raise exception 'Channel name must be between 2 and 48 characters';
    end if;
    if length(v_description) > 240 then
        raise exception 'Channel description is too long';
    end if;

    insert into public.channels (name, description, is_private, owner_id)
    values (v_name, v_description, coalesce(p_is_private, true), v_user_id)
    returning id into v_channel_id;

    return v_channel_id;
end;
$$;

create or replace function public.create_nighthex_channel(
    p_name text,
    p_description text default '',
    p_is_private boolean default true
)
returns uuid
language sql
security invoker
set search_path = ''
as $$
    select private.nighthex_impl_create_channel(p_name, p_description, p_is_private);
$$;

revoke all on function private.nighthex_impl_create_channel(text, text, boolean) from public, anon;
grant execute on function private.nighthex_impl_create_channel(text, text, boolean) to authenticated;
revoke all on function public.create_nighthex_channel(text, text, boolean) from public, anon;
grant execute on function public.create_nighthex_channel(text, text, boolean) to authenticated;
