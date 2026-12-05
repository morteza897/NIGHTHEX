# NIGHTHEX daily disappearing messages

- Daily cutoff: 00:00 Asia/Tehran (20:30 UTC).
- The UI countdown warns from 23:45 to midnight.
- The database job removes rows older than the current Tehran calendar day from `public.messages` and `public.channel_posts`.
- A late run does not delete messages created on the new Tehran calendar day.
- A private audit row records only run time, cutoff, and row counts; it never stores message content.
- The SQL function is private and cannot be called by app users.

## Deployment status and limitations

The migration creates the scheduled job, but the project's messaging migrations (including the creation of `public.messages` and `public.channel_posts`) are not yet applied. Until those tables exist, the job safely performs a no-op. The job starts deleting prior-day messages once the messaging schema is deployed.

Object Storage cleanup is intentionally not performed by SQL: Supabase requires file deletion through the Storage API, not direct writes to `storage.objects`. The current Android app does not yet upload chat attachments as part of messaging. A separate privileged Storage API cleanup function must be deployed and tested before claiming server-stored images are removed at midnight.

This is destructive by design. Users can copy, screenshot, or save media locally before midnight; local Downloads files are not deleted.
