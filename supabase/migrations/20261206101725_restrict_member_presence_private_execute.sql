revoke all on function private.nighthex_impl_touch_my_device_session(uuid) from public, anon;
revoke all on function private.nighthex_impl_admin_get_member_presence() from public, anon;
grant execute on function private.nighthex_impl_touch_my_device_session(uuid) to authenticated;
grant execute on function private.nighthex_impl_admin_get_member_presence() to authenticated;
