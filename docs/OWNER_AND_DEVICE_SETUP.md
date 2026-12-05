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

This creates the account centrally; the owner does not need to use the app's public registration form. Migrations `0027_single_owner_admin.sql` and `0028_lock_admin_to_owner_email.sql` enforce one administrator and require the exact verified JWT email `sfmorteza690@gmail.com` as well as the matching Auth UUID in `app_admins`. The email is not merely a visual filter. No email or password is hardcoded in the APK. Do not reuse a password that has been shared in chat or another service.

## Administration screen

After the owner account is inserted into `app_admins`, only that account with the exact owner email receives the **مدیریت / Administration** section in Settings. It loads a server-authorized directory of members (display name, username, join date, access status). From there the owner can block/unblock app access or remove a member from the NIGHTHEX main channel. Blocking app access causes the blocked notice to appear when the account next signs in or restores its session. The owner can also select another member's post inside the NIGHTHEX main channel and delete it through a server-authorized moderation RPC; editing other members' posts is not allowed. Message moderation stays inside the channel, not in the global directory. The directory RPC is not executable by anonymous users and validates owner identity on the server.

## Two-device rule and device security

Migrations `0015` and `0035`–`0038` enforce a maximum of two registered Android app devices per account. The app refreshes the device's last-seen timestamp when it returns to the foreground. In Settings → Trusted devices, a member can view their own active devices and revoke another device. A revoked device is recorded in a server-side denylist and cannot silently register again from its old refresh session; it must perform a new password sign-in. Existing access JWTs can remain valid until expiry, so revocation is not instantaneous.

Inactive registrations are cleaned after 30 days. A device identifier is app-scoped and based on Android's app/device identifier; it is not hardware attestation, and a modified client could attempt to spoof it. The two-device cap is a useful account-session control, not an unbreakable anti-sharing mechanism.

The app lock defaults to enabled when the phone has secure authentication configured. It uses Android BiometricPrompt with strong biometrics or the device's secure screen credential, and locks when the app leaves the foreground. It can be changed in Settings. Refresh tokens are encrypted with AES-GCM using an Android Keystore key; Android app backup is disabled and cleartext HTTP traffic is disabled. Android 13+ task-switcher previews are hidden, while user screenshots remain allowed intentionally. Sessions and device trust are rechecked on foreground and periodically while the app stays open. New registrations require 12+ characters with uppercase, lowercase, a number, and a symbol; existing users can continue signing in with their existing password.


## Deployment

Migrations are not automatically applied by GitHub. The current Supabase project has migrations through `0038_bind_device_reauth_to_revocation_time.sql` applied. Supabase's breached-password (Have I Been Pwned) check is a Pro-and-above feature and is not available on the current Free plan. Migrations 0031/0032 intentionally cancel automatic owner assignment at public signup: allowing an unverified email to auto-claim ownership could let an attacker pre-register the owner's email and choose the password. Create the account privately in Supabase Auth, then insert its Auth UUID into `app_admins`. Keep the migration chain in GitHub aligned with the live project. Then test the command center with an owner account and a separate ordinary member account.
