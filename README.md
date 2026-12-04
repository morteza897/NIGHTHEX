# NIGHTHEX

Private messaging network for Android, with Persian and English UI.

## Project status

- Android Kotlin + Jetpack Compose app.
- Matte black and dark olive visual theme.
- Supabase email/password authentication.
- Account language preference stored in the user's profile.
- Encrypted refresh-token storage using Android Keystore.
- Automatic session restoration and refresh.
- Sign-in and registration screens in Persian and English.
- Supabase schema foundations for private conversations, channels, and owner-only account blocking.

The messaging database migrations are foundations; the full chat, member discovery, channel UI, realtime delivery, media handling, and final APK are still under development.

## Supabase setup

Run the SQL files in `supabase/migrations/` in numeric order from the Supabase SQL Editor:

1. `0001_user_profiles.sql`
2. `0002_messaging_foundation.sql`
3. `0003_owner_controls_and_account_blocks.sql`

The first migration is safe to re-run for the profile table and policies. The later migrations create RLS-protected messaging tables and account controls.

After creating the first NIGHTHEX account, appoint the application owner by inserting that account's Auth user UUID in the SQL Editor:

```sql
insert into public.app_admins (user_id)
values ('YOUR_AUTH_USER_UUID')
on conflict (user_id) do nothing;
```

Replace the placeholder with the UUID from Supabase Authentication → Users. Never put an owner flag or a Supabase service-role key in the Android app.

Application owners can block or unblock accounts through the `admin_set_user_blocked` database function. Owner status does not grant access to private conversation messages or private channel posts. Private content remains limited to its members.

## Build validation

GitHub Actions runs `gradle compileDebugKotlin` on pushes to `main`. This validates Kotlin compilation; it is not the final APK build.

## Deferred feature activation policy

The remaining product capabilities are intentionally not being switched on one by one. They will be reviewed together near the end of development, with their final behavior, permissions, privacy rules, and user experience agreed as one coherent plan. Only after that review will the remaining feature set be implemented and enabled in a coordinated integration phase.

Until then, work is limited to foundations that do not prematurely expose unfinished features:
- authentication, session handling, and profile foundations;
- database structure and row-level security;
- shared app architecture, localization, and design consistency;
- automated validation, tests, and technical documentation.

Placeholder screens are not considered working features. No unfinished messaging, calls, media sharing, discovery, or administration controls should be presented as operational until their end-to-end implementation and security checks are complete.

## Quality checks

The GitHub Actions validation workflow runs JVM unit tests and Kotlin compilation. A passing result is not proof that the app has been tested on physical devices or that the Supabase migrations have been applied. Final integrated feature testing and APK packaging remain later milestones.
