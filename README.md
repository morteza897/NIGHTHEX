# NIGHTHEX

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
- Daily Tehran-time cleanup of chat content and chat media, with scheduled retries.
- App lock, encrypted refresh-token storage using Android Keystore, two-device account limit, and device-session revocation.
- Unread-count tracking and message refresh polling.
- FCM Android client integration, per-device push-token registration, a secured Supabase dispatch Edge Function, and an insert trigger for the NIGHTHEX channel are deployed. Actual delivery remains inactive until the Firebase service-account JSON is added as the Edge Function secret `FIREBASE_SERVICE_ACCOUNT_JSON`.

## Backend

Supabase project contains the messaging, membership, moderation, device-session, attachment, cleanup, read-cursor, and push-token schema. Service-role credentials are server-side only and must never be included in the Android app or committed to this repository.

The private chat-media bucket is separate from the optional personal cloud-file feature. The current Supabase Free storage allowance is shared project capacity; the desired 10 GiB per-member allocation is a target, not guaranteed available capacity. Disabled external providers must not be counted as usable storage.

## Validation status

GitHub Actions validates Kotlin compilation and JVM unit tests. A passing CI run does not replace:
- real sign-up, email confirmation, and sign-in tests;
- two-account and two-device messaging/moderation tests;
- attachment upload, download, and midnight cleanup tests;
- push delivery tests on Android 9+ and Android 13+;
- physical-device checks for biometric/device-credential lock and notification behavior.

Android notification permission is requested at runtime only on Android 13+. Android 9–12 use the platform's normal notification settings.

**No APK has been generated.** APK packaging is intentionally reserved for the final release step after the integrated feature set and device tests are complete.
