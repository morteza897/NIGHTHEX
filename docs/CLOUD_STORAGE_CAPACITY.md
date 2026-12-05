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
Migration 0016_multi_cloud_storage_quotas.sql and the matching Android UI are staged in GitHub. They must be reviewed and applied as part of the coordinated final integration after the preceding database migrations are reconciled. The current Supabase database has only migration 0008_private_cloud_storage applied, so the 100-member cap and per-account quota are not active yet.
