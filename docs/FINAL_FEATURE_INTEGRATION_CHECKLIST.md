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
8. Test private conversation and private channel access using member and non-member accounts, including the owner account.
9. Verify the app on physical Android devices and different screen sizes.
10. Only after the integrated release candidate passes, create and verify the final APK.

## Deferred capabilities

The following areas are intentionally not being activated during the foundation phase:

- Direct and group messaging foundations, including sending/history and sender-authorized edit/soft-delete UI; end-to-end multi-account verification and coordinated activation remain pending. Delivery state is not implemented.
- Member discovery, search, contact relationships, and requests.
- Public/private channel creation, membership, publishing, and moderation. Migration 0012 reserves the singleton NATHEX system channel, removes human ownership, and blocks ordinary clients from creating or changing it.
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

Current work includes authentication and session foundations, profile/language foundations, messaging database foundations, private cloud-storage access policies, automated checks, and documentation. These server migrations (0002–0012) remain staged in GitHub and are not active until reviewed and applied to Supabase. Migration 0012 also hardens direct-chat creation and channel invitations against blocked recipients. No deferred capability should be advertised as operational until it passes the release gates above.
