# NIGHTHEX daily disappearing messages

## Retention boundary

- Retention day uses the `Asia/Tehran` calendar.
- The daily cutoff is 00:00 Tehran, scheduled at 20:30 UTC.
- The UI displays the red floating countdown during the final 15 minutes.
- Database cleanup deletes rows with `created_at` earlier than the current Tehran midnight from `public.messages` and `public.channel_posts`.
- If a scheduled run is delayed, content created after the new Tehran midnight is retained.
- The encrypted local Saved Messages list is cleared on the first app check after the Tehran date changes; the app checks every 15 seconds while the messaging shell is active and checks again after it is reopened.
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

- The cron job is active.
- The Edge Function is deployed and an authenticated end-to-end dispatch returned HTTP 200. The test bucket was empty, so the verified deletion count was zero.
- The database messaging tables `public.messages` and `public.channel_posts` do not yet exist in the live project because the core messaging migrations have not been deployed. The database cleanup function safely no-ops until those tables are installed.
- The Android chat attachment picker/uploader is not yet wired to `nighthex-chat-media`; until it is, the bucket has no app-originated chat uploads to purge.
- These two integration dependencies must be completed before claiming that live chat messages and chat photos are being deleted in production.

The cleanup is destructive by design. Users may copy, screenshot, or save content locally before midnight. The app does not automatically download or delete files from the user's Downloads folder.
