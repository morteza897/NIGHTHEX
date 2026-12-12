-- Restore the authenticated public RPC used by the Android client.
-- The implementation was moved to private.nighthex_impl_ensure_main_channel_member
-- by 20261209084500_move_remaining_security_definers_private.sql.
create or replace function public.get_main_channel_id()
returns uuid
language plpgsql
volatile
security definer
set search_path = ''
as $$
declare
    v_user_id uuid := (select auth.uid());
begin
    if v_user_id is null or not public.is_account_active() then
        raise exception 'An active signed-in account is required'
            using errcode = '42501';
    end if;

    return private.nighthex_impl_ensure_main_channel_member(v_user_id);
end;
$$;

revoke all on function public.get_main_channel_id() from public, anon;
grant execute on function public.get_main_channel_id() to authenticated;
