# NIGHTHEX daily disappearing messages

## Retention boundary

- Retention day uses the `Asia/Tehran` calendar.
- The daily cutoff is 00:00 Tehran, scheduled at 20:30 UTC.
- The UI displays a red floating countdown overlay below the app header during the final 15 minutes; it updates every second and is hidden from the personal Saved Messages screen.
- Database cleanup deletes rows with `created_at` earlier than the current Tehran midnight from `public.messages` and `public.channel_posts`.
- If a scheduled run is delayed, content created after the new Tehran midnight is retained.
- Personal Saved Messages, their encrypted attachments, and app-private saved files are explicitly excluded from midnight cleanup. Only shared chat messages/channel posts and objects in `nighthex-chat-media` are purged.
- Local Downloads and screenshots are not deleted.

## Server media cleanup

- A dedicated private bucket, `nighthex-chat-media`, is reserved only for chat attachments.
- Object names must be flat and start with the owner's UUID followed by an underscore.
- A deployed Edge Function, `nighthex-daily-cleanup`, validates a random 256-bit token against a hash stored in a private table. The plaintext token is held in Supabase Vault.
- The Edge Function uses the server-injected secret key and Supabase Storage API to list and delete only chat-media objects older than the Tehran midnight cutoff. It does not directly delete rows from `storage.objects`.
- The existing `nighthex-user-files` personal cloud bucket is intentionally not purged; it may contain documents and personal files rather than temporary chat attachments.
- The scheduled database function first performs database cleanup, then dispatches the Edge Function through `pg_net`.
- The active primary cron job `nighthex-daily-message-purge` runs at 20:30 UTC (00:00 Asia/Tehran). Active idempotent retries `nighthex-daily-cleanup-retry-5m` and `nighthex-daily-cleanup-retry-15m` run at 20:35 and 20:45 UTC (00:05 and 00:15 Tehran) to recover from transient Storage/API failures.

## Verification and remaining integration

- Core messaging migrations 0001–0007 and 0009–0015 have now been applied to the live Supabase project. The message, channel, membership, profile, account-access, and device-session tables exist with RLS enabled.
- The single shared `NIGHTHEX` channel is the only channel available to normal members. New accounts are automatically added to it; ordinary channel creation, invitations, direct chats, and group chats are disabled by the product-scope migration.
- The database cleanup function finds `public.messages` and `public.channel_posts` and deletes rows older than the current Tehran midnight. Live verification confirmed all three cron jobs are active and their recorded executions through 2026-12-08 succeeded. The purge history confirms the 2026-12-08 midnight run removed 3 expired messages and 12 expired channel posts; the 5- and 15-minute retries completed successfully with zero additional rows to delete. A manual end-to-end Edge Function dispatch after the security update returned HTTP 200.
- The dedicated `nighthex-chat-media` bucket and Edge Function are deployed. The function uses the service-role key internally and the cleanup token verification RPC is no longer callable by anon/authenticated clients.
- The Android chat attachment picker/uploader is wired to `MessagingRepository.uploadChatAttachment` and the private `nighthex-chat-media` bucket. Uploads are limited to 50 MiB, and the nightly Edge Function scans only this bucket; the separate `nighthex-user-files` personal bucket remains excluded.
- The app countdown policy has JVM boundary tests for the exact 15-minute start, Tehran timezone behavior, and hiding at midnight. The floating overlay has been wired into the main app shell. Real-device checks of visual placement, midnight behavior, and end-to-end upload/deletion remain deferred until the planned physical-device testing stage.

The cleanup is destructive by design. Users may copy, screenshot, or save content locally before midnight. The app does not automatically download or delete files from the user's Downloads folder.
