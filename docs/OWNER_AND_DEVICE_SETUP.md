# NIGHTHEX owner provisioning and device limit

## Owner account

The Android app and public Git repository must never contain the owner's password or a Supabase service-role key.

Create the owner Auth user privately in the Supabase Dashboard:
1. Open Authentication → Users → Add user.
2. Enter the owner's email and a newly chosen unique password.
3. Confirm the email from the dashboard if the project settings require it.
4. Copy the new Auth user UUID.
5. In SQL Editor, grant the owner role:

```sql
insert into public.app_admins (user_id)
values ('PASTE_AUTH_USER_UUID_HERE')
on conflict (user_id) do nothing;
```

This creates the account centrally; the owner does not need to use the app's public registration form. Migration `0027_single_owner_admin.sql` enforces exactly one administrator account. The email is used to sign in, while the server authorizes the account by its Auth UUID in `app_admins`; no email or password is hardcoded in the APK. Do not reuse a password that has been shared in chat or another service.

## Administration screen

After the owner account is inserted into `app_admins`, only that account receives the **مدیریت / Administration** section in Settings. It loads a server-authorized directory of members (display name, username, join date, access status). From there the owner can block/unblock app access or remove a member from the NIGHTHEX main channel. Blocking app access causes the blocked notice to appear when the account next signs in or restores its session. Message moderation remains inside the relevant conversation/channel, not in this global member directory. The directory RPC verifies the owner role on the server and is not executable by anonymous users.

## Two-device rule

Migration `0015_two_devices_per_account.sql` tracks app-scoped Android device identifiers on the server. Each account can register at most two devices. A device is released on sign-out. Inactive device registrations expire after 30 days, so a lost/unavailable device may continue occupying a slot until expiry unless an administrator removes its row through a controlled server-side procedure.

The limit is enforced by server RPCs during sign-in and session restoration. It is an application-level device limit, not hardware attestation: a modified client could attempt to spoof its device identifier. Do not describe it as an unbreakable anti-sharing mechanism.

## Deployment

Migrations are not automatically applied by GitHub. The current Supabase project has migrations `0026_admin_member_directory.sql` and `0027_single_owner_admin.sql` applied. Keep the migration chain in GitHub aligned with the live project. Before release, provision the one owner account privately, then test the command center with an owner account and a separate ordinary member account.
