# NIGHTHEX

**Prepared release:** `1.0.5` (Android `versionCode` `10005`). The latest published release is `1.0.4`; version `1.0.5` is being prepared and has not been tagged or published.

Private Android messaging app for the NIGHTHEX member community.

## Product scope

- Android app package: `com.nighthex.app`; minimum Android version: 8.0 (API 26).
- Persian (RTL) and English (LTR) interface.
- Matte black and deep-blue default theme, plus Hacker, Tactical, and Royal themes.
- One private shared member channel named **NIGHTHEX**, automatically joined after successful account creation.
- A personal **Saved Messages** area, private to the current account.
- Owner-only member management, account blocking, channel removal, and moderation of posts in the shared channel.
- No direct/group conversations or additional channel creation in the current agreed product scope.
- Chat attachments use the private `nighthex-chat-media` Supabase Storage bucket and member-scoped access policies.
- Daily Tehran-time cleanup applies to shared-channel chat content and chat media; it must never delete personal Saved Messages or their attachments.
- App lock, encrypted refresh-token storage using Android Keystore, two-device account limit, and device-session revocation.
- Unread-count tracking and message refresh polling.
- Android ntfy notification streaming uses one cryptographically random shared room topic for active NIGHTHEX members, a secured Supabase dispatch Edge Function, and an insert trigger for the NIGHTHEX channel. Notifications intentionally contain only a generic new-message alert, never message text or sender identity.

## Newly approved requirements — Saved Messages and app updates

These are mandatory additions to the product requirements and must be implemented and tested before final release:

1. **Rich Saved Messages:** each personal note can include text and attached photos, videos, and audio recordings/files. The UI must support viewing or playing supported attachments and removing individual attachments safely.
2. **Persistent phone storage:** Saved Messages and their media attachments must be stored persistently in the device's app-private storage (or an explicitly selected user storage location where appropriate). They must be excluded from the daily Tehran cleanup. Storage must survive app restarts and ordinary app updates. Do not promise survival after the user uninstalls the app or clears its data unless a verified backup/export or cloud-sync feature is implemented.
3. **User-controlled app updates:** the Settings screen checks the GitHub latest release, compares numeric version components, and opens the signed APK asset or release page when a newer version exists. A tag-triggered release workflow builds and publishes the APK. Android verifies package signing identity and asks the user to confirm installation; silent installation is not claimed.

## Saved Messages implementation

- Text notes remain encrypted with AES-GCM using an account-scoped Android Keystore key and encrypted SharedPreferences; writes use synchronous commit before the UI reports success.
- If existing encrypted notes cannot be authenticated or legacy migration fails, NIGHTHEX refuses to overwrite the unreadable data.
- Photos, videos, audio, and other selected documents are copied into account-scoped app-private storage, encrypted at rest with AES-GCM, atomically finalized after a successful write, and limited to 250 MiB per attachment.
- Images show an in-app thumbnail preview. Videos, audio, and other supported documents open through Android's installed viewer/player apps; Android's document picker is used, so NIGHTHEX does not need broad storage permission.
- Attachment metadata is committed before the UI confirms success. If metadata persistence fails, the newly imported encrypted file is removed rather than becoming an orphan.
- Decrypted preview/open copies are created only in account-scoped private cache, finalized atomically after authenticated decryption, and removed when the saved attachment is deleted.
- Saved Messages no longer has a Tehran-midnight deletion timer. Shared channel/chat cleanup remains separate and unchanged: its database routine only removes expired shared `messages`/`channel_posts`, and its Storage cleanup only scans the `nighthex-chat-media` bucket. Personal Saved Messages are local files/preferences and are not in either cleanup path.
- App-private files survive normal app restarts and app updates, but Android removes them if the app is uninstalled or its data is cleared. Export/restore across uninstall is not implemented.

## App update implementation

- Settings checks the GitHub latest release and opens the APK asset when a numerically newer tag is published.
- Push the semantic version tag `v1.0.5` only after final checks and explicit release approval; the tag triggers the signed-release workflow.
- Before publishing any tag, configure these repository Actions secrets: NIGHTHEX_KEYSTORE_BASE64, NIGHTHEX_KEYSTORE_PASSWORD, NIGHTHEX_KEY_ALIAS, and NIGHTHEX_KEY_PASSWORD.
- The signing keystore must be the same keystore used for the first installed NIGHTHEX release and must be backed up securely. Never commit it or paste it into chat. If an earlier installed APK was signed with a different key, Android will reject the update.
- The app update flow is not yet physically tested. First release signing secrets and a compatible signing key must be configured by the owner.

## Backend

Supabase project contains the messaging, membership, moderation, device-session, attachment, cleanup, read-cursor, and push-token schema. Service-role credentials are server-side only and must never be included in the Android app or committed to this repository.

The private chat-media bucket is separate from the optional personal cloud-file feature. The current Supabase Free storage allowance is shared project capacity; the desired 10 GiB per-member allocation is a target, not guaranteed available capacity. Disabled external providers must not be counted as usable storage.

## Validation status

GitHub Actions validates Kotlin compilation and JVM unit tests. A passing CI run does not replace:
- real sign-up, email confirmation, and sign-in tests;
- two-account and two-device messaging/moderation tests;
- attachment upload, download, and midnight cleanup tests;
- Saved Messages persistence, encrypted rich-media attachment, and update-installation tests on physical devices;
- ntfy notification delivery and long-running foreground-service tests on Android 9+ and Android 13+;
- physical-device checks for biometric/device-credential lock and notification behavior.

Android notification permission is requested at runtime only on Android 13+. Android 9–12 use the platform's normal notification settings.

Signed APK releases `v1.0.2`, `v1.0.3`, and `v1.0.4` are published. Version `v1.0.5` is not yet published. Debug test-APK workflows are manual-only; do not push the release tag until integrated feature checks, physical-device tests, and explicit release approval are complete.

## Notification privacy and service limits

- The hosted ntfy.sh service uses public topics; the NIGHTHEX room uses one cryptographically random 256-bit topic name, treated as a bearer secret and shared only with active members.
- The ntfy message is generic ("new message in NIGHTHEX") and contains no private chat text, sender name, user ID, or attachment details.
- The topic is encrypted at rest on Android with Android Keystore and is returned only to authenticated channel members through a membership-checked RPC.
- ntfy.sh free usage is rate-limited (currently documented at 250 published messages per day per visitor). A single shared topic keeps publishing to one event per channel post, but a very busy group can still exceed this quota.
- The Android client uses a persistent remote-messaging foreground service for its direct ntfy stream. This displays an ongoing notification and may increase battery use. Device vendors (including Huawei/EMUI) may still stop background services; reliable delivery must be tested on physical devices.
- ntfy.sh is a third-party notification relay. The shared topic acts as a secret, not a server-enforced private ACL; an active member could share it. Do not treat this relay as an end-to-end encrypted channel.
