# NIGHTHEX

Android messaging app with Persian and English UI, a matte dark interface, and a secure Supabase-backed foundation.

## Current development status

The first half of the application foundation is in place:

- Kotlin + Jetpack Compose Android application.
- Four selectable themes (Future default, Hacker, Tactical, Royal), with the choice persisted on device.
- Persian RTL and English LTR layout.
- Supabase email/password authentication and account language preference.
- Encrypted refresh-token storage using Android Keystore.
- Unified inbox projection for the current user's conversations and joined channels, ordered by latest activity.
- Platform-wide NATHEX main channel schema and message repository.
- Direct conversation creation by a member username.
- Channel creation and owner-authorized member invitations.
- Separate conversation screens with message loading and sending.
- Inbox refresh polling and conversation refresh polling (not push/realtime delivery).
- Saved Messages stored locally with AES-GCM encryption backed by Android Keystore.
- Unit tests for authentication validation and CI compilation checks.

This is an approximately 50% development milestone, not a finished messaging product. Several end-to-end integrations and device tests remain.

## Supabase setup

Run the SQL files in supabase/migrations/ in numeric order from the Supabase SQL Editor:

1. 0001_user_profiles.sql
2. 0002_messaging_foundation.sql
3. 0003_owner_controls_and_account_blocks.sql
4. 0004_unified_inbox.sql
5. 0005_nathex_main_channel.sql
6. 0006_member_usernames.sql

Migrations 0004–0006 add the authenticated unified inbox, the platform-wide NATHEX channel, and stable shareable member usernames. The Android messaging calls will not work against a Supabase project until all required migrations have been applied successfully.

After creating the first NIGHTHEX account, appoint the application owner by inserting that account's Auth user UUID in the SQL Editor:

    insert into public.app_admins (user_id)
    values ('YOUR_AUTH_USER_UUID')
    on conflict (user_id) do nothing;

Replace the placeholder with the UUID from Supabase Authentication → Users. Never put an owner flag or a Supabase service-role key in the Android app.

Application owners can block or unblock accounts through the admin_set_user_blocked database function. Owner status does not grant access to private conversation messages or private channel posts. Private content remains limited to its members. The NATHEX main channel is a separate platform-wide channel for authenticated, active accounts.

## Current limitations

- Inbox and conversation refresh currently use polling; Supabase Realtime subscriptions and push notifications are not yet implemented.
- Member discovery currently starts a direct chat by exact username; a full searchable contacts directory is not yet complete.
- Channel creation and invitation UI is connected to the repository layer, but requires the migrations above and real multi-account testing.
- Media uploads, voice/video calls, message reactions, delivery/read receipts, advanced moderation, and production-grade notification handling remain unfinished.
- Saved Messages are encrypted on the current device; cloud sync and backup are not implemented.
- No final APK has been generated. APK packaging remains reserved for the end of the project.

## Build validation

GitHub Actions runs JVM unit tests and Kotlin compilation on pushes to main. A passing result validates compilation and tests; it does not prove that Supabase migrations have been applied or that the app has passed physical-device and multi-account testing.

## Coordinated feature activation

The remaining capabilities will be reviewed and activated together near the end of development. Until then, work focuses on implementation foundations, security policies, validation, and documentation. No unfinished feature should be described as production-ready before end-to-end and security checks are complete.