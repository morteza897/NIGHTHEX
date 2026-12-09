# NIGHTHEX daily disappearing messages

## Retention boundary

- Retention day uses the `Asia/Tehran` calendar.
- The daily cutoff is 00:00 Tehran, scheduled at 20:30 UTC.
- The UI displays the red floating countdown during the final 15 minutes.
- Database cleanup deletes rows with `created_at` earlier than the current Tehran midnight from `public.messages` and `public.channel_posts`.
- If a scheduled run is delayed, content created after the new Tehran midnight is retained.
- The local Saved Messages list is cleared on the first app check after the Tehran date changes. The app checks immediately on entry/resume and every 15 seconds while the messaging shell is active. The per-account encrypted cache and its Android Keystore key are removed together; first-run initialization preserves existing saved notes.
- Local Downloads and screenshots are not deleted.

## Server media cleanup

- A dedicated private bucket, `nighthex-chat-media`, is reserved only for chat attachments.
- Object names must be flat and start with the owner's UUID followed by an underscore.
- A deployed Edge Function, `nighthex-daily-cleanup`, validates a random 256-bit token against a hash stored in a private table. The plaintext token is held in Supabase Vault.
- The Edge Function uses the server-injected secret key and Supabase Storage API to list and delete only chat-media objects older than the Tehran midnight cutoff. It does not directly delete rows from `storage.objects`.
- The existing `nighthex-user-files` personal cloud bucket is intentionally not purged; it may contain documents and personal files rather than temporary chat attachments.
- The scheduled database function first performs database cleanup, then dispatches the Edge Function through `pg_net`.
- The primary cron job runs at 20:30 UTC (00:00 Asia/Tehran), with idempotent retry dispatches at 20:35 and 20:45 UTC (00:05 and 00:15 Tehran) to recover from transient Storage/API failures.

## Verification and remaining integration

- Core messaging migrations 0001–0007 and 0009–0015 have now been applied to the live Supabase project. The message, channel, membership, profile, account-access, and device-session tables exist with RLS enabled.
- The single shared `NIGHTHEX` channel is the only channel available to normal members. New accounts are automatically added to it; ordinary channel creation, invitations, direct chats, and group chats are disabled by the product-scope migration.
- The database cleanup function now finds `public.messages` and `public.channel_posts` and deletes rows older than the current Tehran midnight. A manual end-to-end cleanup dispatch after the latest security update returned HTTP 200; the project had no old messages or media to delete during the test.
- The dedicated `nighthex-chat-media` bucket and Edge Function are deployed. The function uses the service-role key internally and the cleanup token verification RPC is no longer callable by anon/authenticated clients.
- The Android chat attachment picker/uploader is not yet wired to `nighthex-chat-media`, so real app-uploaded chat photos are not yet being stored or deleted by the nightly job.
- There are currently no registered member accounts in the project, so authenticated multi-account send/receive, membership, and owner workflows still require real-device verification before release.

The cleanup is destructive by design. Users may copy, screenshot, or save content locally before midnight. The app does not automatically download or delete files from the user's Downloads folder.
