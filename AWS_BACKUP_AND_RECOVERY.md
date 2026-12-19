# Backup and Recovery

## Current database backup

TiDB Cloud is the selected production database according to the current project status. The owner reported a successful scheduled backup and a restore to a separate test instance. This report does not independently verify the provider console, restored schema, row counts, or application behavior against the restored copy. TiDB backups are independent of EC2 EBS snapshots.

## AWS backup preparation

Terraform can create an optional private S3 bucket for a separately approved database export. It blocks public access, enables AES-256 server-side encryption and versioning, and expires exports and noncurrent versions after the configured retention period (default 30 days). It does not make or export a database backup. Bucket creation, storage, requests, and transfer may incur charges.

The app's AWS destination is not enabled and no export command has been run. Use a TiDB-supported export tool only after checking the current TiDB Cloud export documentation, credentials method, data handling approval, and target test database. Do not place passwords, tokens, OTPs, or unnecessary personal information in an export or filename.

## Restore acceptance

For an isolated restore rehearsal, verify the provider backup is available, restore into a separate test database/instance, run the Flyway and Hibernate schema checks, compare table/row counts without printing secrets, and run health plus registration/login/session tests against the restored endpoint. Keep the original database unchanged. A successful backup job alone does not prove recoverability.

For AWS exports, verify object checksum and size after upload, download only into an access-controlled temporary directory, restore only into a separate test database, and remove the temporary local copy after review. Never test by overwriting the production database.
