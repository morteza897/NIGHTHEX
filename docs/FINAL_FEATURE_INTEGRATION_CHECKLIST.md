# NIGHTHEX final feature integration checklist

This document records the features that must remain deferred until the coordinated final review. It is a planning checklist, not a claim that these features are implemented.

## Review order

1. Confirm the final product scope against the original feature list. Keep the six removed voice/video calling items removed; do not renumber the remaining original item numbers.
2. Agree on the complete user experience for each retained capability before enabling any of them.
3. Review data ownership, membership, permissions, abuse controls, and privacy for every feature.
4. Implement the retained capabilities behind internal development gates, without exposing incomplete actions to normal users.
5. Integrate the complete feature set in one coordinated release candidate.
6. Run database migration checks, automated tests, security tests, and multi-account device tests.
7. Test registration, email confirmation, sign-in, session expiry, sign-out, and account suspension.
8. Test the shared NIGHTHEX channel with multiple member accounts, including blocked-account behavior and the owner account; confirm there is no private-content or channel-creation path.
9. Verify the app on physical Android devices and different screen sizes.
10. Only after the integrated release candidate passes, create and verify the final APK.

## Deferred capabilities

The following areas are intentionally not being activated during the foundation phase:

- Direct/group conversations, member discovery, contact relationships, and requests are out of the current single-room product scope. Their RPCs are revoked and no entry points are exposed in the app.
- Additional public/private channel creation, invitations, and membership management are out of scope. The shared NIGHTHEX channel is the only member channel; account creation automatically joins each member to it.
- Private cloud files: bucket and owner-only policies are staged in migration 0008; streaming upload/download and paginated listing are implemented without an app-imposed file-size ceiling. Actual provider per-file limits, free quota, and bandwidth still apply and must be verified.
- Verify the Supabase Free plan's current storage and bandwidth allowances before promising any total quota; do not enable paid overages or services without explicit approval.
- Notifications, unread counts, and synchronization across devices.
- Owner dashboard, account lookup, blocking/unblocking, and audit history.
- Any additional retained capabilities from the original NIGHTHEX scope.

## Release gates

A capability is not considered complete merely because a screen, database table, or button exists. It must have:
- A complete user flow on Android.
- Server-side authorization and row-level security.
- Correct behavior for unauthorized and suspended accounts.
- Loading, empty, offline, retry, and error states.
- Automated tests where practical and manual multi-account verification.
- Persian and English text and right-to-left layout review.

## Privacy invariants

- Application ownership does not grant access to private conversation content.
- Application ownership does not grant access to private channel content.
- Private content is accessible only to authorized members, enforced by server-side policies.
- No Supabase service-role key, admin secret, or owner privilege is embedded in the Android APK.
- Only the server-authorized owner role may block or unblock accounts.
- Removed calling features must not be reintroduced without an explicit scope review.

## Current foundation phase

Current work includes authentication and session foundations, profile/language foundations, the single-room messaging schema, shared NIGHTHEX membership, RLS policies, unified inbox RPC, account access controls, and two-device registration. Messaging migrations 0001–0007 and 0009–0015 plus migration 0024 have been applied to Supabase. Migration 0013 enforces the single-room scope and revokes direct/group conversation and channel-invite RPCs. Migration 0024 makes the shared NIGHTHEX room private to actual members; membership is assigned on signup and re-ensured by the authenticated main-room RPC. Backend SQL/RLS checks passed for member send/read, shared visibility between members, inbox/main-room RPCs, author-only edits, and denial of channel discovery/read/write for non-members and anonymous users. Temporary test users and posts were rolled back or removed. Android send/read UI is present and polls for new posts, and the latest Kotlin compile/unit-test workflow passed; it has not yet been verified through real sign-in and messaging on physical Android devices because there are no registered member accounts. The inbox keeps NIGHTHEX pinned above the local AES-GCM encrypted Saved Messages section; no direct/group chat or extra-channel entry point is exposed. Do not call messaging fully release-ready until those tests pass.


## Multi-provider cloud capacity (staged)
- Product target: up to 100 member accounts, each allocated 10 GiB (1,000 GiB total logical allocation).
- Migration 0016 stages a server-side member cap, per-account quota ledger, a provider registry, and quota-aware upload authorization.
- The active Supabase Free provider is recorded with its current 1 GiB shared project allowance. Cloudflare R2, Backblaze B2, and Amazon S3 are disabled provider slots only; no external account, bucket, credentials, or paid service has been connected.
- The 10 GiB per-user figure is an allocation target, not currently available physical capacity. Uploads remain bounded by the combined capacity of enabled providers; with only Supabase Free enabled, that is 1 GiB shared.
- Actual multi-provider routing, credential storage, failover/replication policy, provider billing review, and physical upload/download verification remain release gates. Never count a disabled provider's capacity.


## December 5, 2026 execution update

- Migrations 0026–0030 are applied to the live Supabase project: owner-only member directory, single-owner uniqueness, exact owner-email guard, main-channel moderation RPC, and the correction to use the actual `edited_at` column when deleting posts.
- Migration 0031 briefly introduced automatic owner appointment at signup, but migration 0032 immediately removed that trigger. This is intentional: auto-appointing an unverified email could allow someone else to pre-register the owner's email and choose the initial password. The owner account must be created privately in Supabase Auth and then inserted into `public.app_admins`.
- The administration RPCs require both the exact owner email `sfmorteza690@gmail.com` in the verified JWT and a matching `app_admins` row. A database uniqueness index allows only one administrator. Test calls confirmed an ordinary authenticated identity and an unappointed identity using the owner email cannot list members or delete channel posts.
- The Settings command center lists members and provides app block/unblock and channel removal. The owner can also select another member's post inside the NIGHTHEX main channel and delete it through a separately authorized server RPC. Editing another member's post remains forbidden.
- The owner Auth account was provisioned privately and the owner row was confirmed in `public.app_admins`; real multi-account/device tests still require a second registered member and physical Android devices.
- The private `nighthex-chat-media` bucket and daily cleanup Edge Function/cron jobs are active. Migration 0033 adds attachment metadata to both message tables; Android now has a document picker, streamed upload (avoids loading large files into memory), image previews with authenticated access, and signed links to open video/other files in a compatible external app. Migration 0034 restricts chat-media reads and uploads to active NIGHTHEX channel members, and was applied to the live project. Owner membership through the revised policy was verified under an authenticated JWT context. Real photo/video send/receive, large-file, and midnight deletion tests on physical devices remain release gates. The separate personal cloud-file feature must not be described as chat-media integration.
- Security hardening for stage 6: refresh tokens are encrypted with AES-GCM using an Android Keystore key; Android backup is disabled and cleartext HTTP traffic is explicitly disabled. App lock defaults to enabled when the device has secure authentication configured, uses Android BiometricPrompt with BIOMETRIC_STRONG or the device credential, and re-locks after the app leaves the foreground. Android 13+ task-switcher previews are hidden; private chat images do not use Coil disk or memory caches; user screenshots remain allowed by design so members can save content as previously requested. Device biometric unlock is a local app lock, not server-side MFA. Refresh tokens rotate on foreground and are periodically refreshed while the app remains open; device trust is rechecked at the same time.
- Device trust refreshes on app foreground. Accounts are limited to two registered devices; Settings lists the user's own devices and allows revoking another device. Revocation is recorded server-side and a revoked device cannot silently re-register using an old session; it must perform a new password sign-in. Existing access JWTs can remain valid until expiry, so revocation is not instantaneous. Device IDs are app-scoped identifiers, not hardware attestation.
- Security advisor still reports intentionally inaccessible RLS tables with no client policies, `pg_net` in the public schema, and authenticated execution of security-definer RPCs. Admin RPCs verify both the exact owner email and `app_admins`; membership/device helpers are restricted to authenticated callers and expose limited per-user state. These warnings are documented, not silently treated as absent.
- Supabase's leaked-password/HIBP check is unavailable on the current Free plan (Supabase documents it as Pro and above). New registrations require at least 12 characters with uppercase, lowercase, a number, and a symbol; existing accounts can still sign in with their existing 8+ character password. The external breached-password check requires a plan upgrade and dashboard setting.
- Android CI passes `compileDebugKotlin` and unit tests for the app-lock, device-list/revocation, and network-cleartext changes. Physical biometric and two-device testing still requires real Android devices. No APK has been built.
- Android CI passed the initial attachment metadata and upload helper commits, and the complete picker/render/send UI commit passed `compileDebugKotlin` plus unit tests. The latest error-handling refinement is still awaiting its final CI result. No APK has been built.
