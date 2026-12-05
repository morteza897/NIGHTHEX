# NIGHTHEX cloud storage capacity plan

## Product allocation target
- Maximum member accounts: 100 (owner included).
- Personal allocation: 10 GiB per account.
- Maximum logical allocation: 1,000 GiB (approximately 1 TiB).

## Current physical capacity
The current Supabase Free plan includes a 1 GiB Storage allowance shared at the organization level across its projects. That is the only enabled provider in the staged registry. It is not 1 GiB per member, and usage by other projects in the organization can reduce the capacity actually remaining for NIGHTHEX.

The app and database therefore distinguish:
- **Allocated quota:** 10 GiB assigned to each account.
- **Connected capacity:** the real combined capacity of enabled storage providers.
- **Used space:** actual bytes stored by the account in NIGHTHEX's private bucket.

Uploads are denied when either the account allocation or currently connected physical capacity would be exceeded. The database quota check serializes concurrent uploads to prevent two simultaneous uploads from bypassing the cap.

## Provider slots
- Supabase — enabled, 1 GiB shared capacity on the current Free plan.
- Cloudflare R2 — disabled placeholder; requires a separately configured account and credentials.
- Backblaze B2 — disabled placeholder; requires a separately configured account and credentials.
- Amazon S3 — disabled placeholder; requires a separately configured account and credentials.

Disabled providers contribute zero capacity. No paid provider is purchased or connected by this change. A provider adapter, server-side secret configuration, routing/failover rules, and real upload/download tests are still required before those providers can be enabled.

## Activation
Migration 0016_multi_cloud_storage_quotas.sql was applied to the Supabase database on 2026-12-05. Verification confirmed: max_members=100, per_user_quota_bytes=10 GiB, and one enabled provider with a configured capacity of 1 GiB. At the time of verification there were zero auth.users, so no per-user quota rows had yet been created; the auth trigger will assign 10 GiB when each account is created. The 100-member cap is now enforced by a database trigger. Uploads remain globally capped by the currently configured 1 GiB capacity and individually capped at 10 GiB. Because the provider adapter/routing for R2, B2, and S3 is not implemented/configured, those providers remain placeholders and do not provide real storage. The existing app upload/download client still targets the Supabase bucket only. Earlier migrations 0001–0007 and 0009–0015 have not been reconciled/applied, so messaging, owner controls, and device limits are not thereby activated.
