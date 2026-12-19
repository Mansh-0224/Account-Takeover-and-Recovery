# AWS Staging Readiness Report

## Current readiness update — 19 December 2026

**Status: NO-GO for an AWS production cutover; local changes are prepared for review.** The checkout was `main` at `2e4ab70` with a clean starting tree. Read-only AWS Core inventory confirmed the existing `t3.micro` EC2 instance is running with instance/system checks `ok`, one attached encrypted 8 GiB volume, no IAM instance profile, and no SSM managed-node registration. In `us-east-1`, the inventory found no CloudTrail trail, CloudWatch alarms/log groups, SNS topics, S3 buckets, EBS snapshots, AWS Backup plans, SSM parameters, Secrets Manager secrets, CloudFront distributions, Route 53 hosted zones, ACM certificates, API Gateway APIs, or WAF web ACLs. GuardDuty inventory returned `SubscriptionRequiredException`, so its state remains unverified.

Local changes now include an explicit Vercel container entrypoint, fail-closed production recovery delivery, safer security and request logging, optional opt-in Terraform definitions, CI checks, and AWS deployment/security documentation. Full Maven tests passed **119/119** on Java 24 using Java 17 release compilation. A fresh JAR was built. Terraform and Docker image validation could not run because Terraform is not installed and the local Docker daemon is unavailable. A Java 17 runtime was not found. No AWS resource, production database, Vercel deployment, or DNS setting was changed.

Immediate blockers remain real recovery delivery, login/recovery throttling, medium-risk step-up verification, Java 17 runtime validation, Terraform/Checkov validation, and cloud-side deployment/monitoring/backup tests. Review [AWS_MANUAL_ACTIONS.md](AWS_MANUAL_ACTIONS.md) before any apply or production rollout.

---

**Reviewed:** 11 December 2026
**Repository:** `main` at `6c0bfe2` (`origin/main` matched at start)
**Scope:** Local source/configuration review only. No AWS account, instance, database, network, DNS, or billing resource was accessed or changed.

## Result

**Not ready for AWS staging deployment yet.** The source builds and all 114 backend tests pass. A production-only Flyway path and initial schema migration are now present, but fresh-database initialization has not been exercised against MySQL, and the existing local schema could not be read. Rate limits, real recovery delivery, Java 17 runtime verification, HTTPS, monitoring, backups, and AWS resource inspection remain outstanding.

## Test and artifact evidence

- Full Maven package build: **114 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**.
- Build ran with Maven **3.9.16** on Java **24.0.2**. The compiler used `--release 17`, so application compilation found no Java API use newer than 17; a Java 17 runtime was not installed in the checked Java directories and was not verified.
- The duplicate-email guard is present in `UserService.create`, with a regression test in `UserServiceTenantIsolationTest`.
- Added a regression test that confirms test recovery codes are not returned under the `prod` profile even if the exposure setting is enabled.
- JAR: `backend/target/ato-containment-backend-0.1.0-SNAPSHOT.jar` — **63,605,637 bytes** (about 60.66 MiB), built 11 December 2026 at 22:00 local time.
- SHA-256: `17FA76A63E2633B319F598B6F3EBBC0A114F107F26A94E7FFEE31DCAFE96E810`.
- `git diff --check`: passed. No database-backed test or browser end-to-end test was run in this audit; the project owner has separately reported local manual checks as passing.
- Flyway dependencies resolved from Spring Boot 3.5.0 dependency management at version 11.7.2; `flyway-core` and `flyway-mysql` are present in the packaged JAR. Application startup tests ran with Flyway disabled under the default profile; no Flyway migration was executed against a database.
- A supplementary `mvn dependency:tree` command could not run because Maven was denied permission to write the dependency-plugin metadata under the user cache. The package build itself resolved the Flyway libraries; the packaged JAR confirms both versions.

The earlier `mvn clean package` attempt failed in Maven's `clean` goal because it could not delete `backend/target/ato-runtime-db/#innodb_redo`. Inspection found MySQL 8 system files and only the `mysql`, `performance_schema`, and `sys` schema directories there; no `ato_db` directory was present. The error log shows MySQL 8.0.46 aborted on 2 December 2026 because it was configured with a missing nested `data` directory. The folder is therefore a failed/temporary MySQL data-directory setup, not ordinary Maven output; the logged server did not start successfully. Windows denied service/process inspection, and no listener on port 3306 was observed, so current activity could not be conclusively determined. The directory remained present and was not intentionally deleted, moved, or changed in this audit. Do not use `mvn clean` on this checkout until the directory is confirmed disposable.

The actual MySQL service schema was unavailable: service/process inspection was denied and port 3306 did not respond as a listener in this session. No schema comparison or SQL mutation was performed. To inspect it from a machine/session with database access, connect with the configured database user and run the read-only column, index, and foreign-key queries in [`docs/04-database-design.md`](docs/04-database-design.md). These queries do not read user rows, password hashes, or token hashes.

## Configuration and security review

- `application-prod.properties` requires `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `APP_CORS_ALLOWED_ORIGINS`; it has no local database fallback. It enables Flyway with automatic baselining disabled, validates migrations, disables Flyway clean, and uses Hibernate `validate`. It also hides server error details, sets application logging to `INFO`, keeps test-code exposure off, and keeps ML shadow-only with ML containment disabled.
- The Maven parent is Spring Boot 3.5.0; it manages Flyway 11.7.2. The required MySQL extension is `org.flywaydb:flyway-mysql`. Spring Boot runs `Flyway.migrate()` at startup when the module is present, before Hibernate schema validation. A migration or validation exception prevents application startup. See [Spring Boot database initialization](https://docs.spring.io/spring-boot/3.5/how-to/data-initialization.html) and [Flyway's MySQL support](https://documentation.red-gate.com/flyway/reference/database-driver-reference/mysql).
- Start the service with `SPRING_PROFILES_ACTIVE=prod`. Keep production secrets in a root-managed environment file readable by systemd, not in source control, shell history, or the deployment command line.
- The default profile still has local-only database fallback values in `application.properties` and `database/init.sql`. Do not use them outside local development.
- CORS uses configured explicit origins and allows the API methods/headers needed by the frontend. For the existing Nginx layout, serve the static frontend and reverse-proxy `/api` on the same HTTPS host; set the single public origin explicitly. No Nginx configuration is included in the repository, so the live proxy and CORS behavior remain unverified.
- Frontend API configuration uses `localhost:8080` for local browsing and same-origin by default elsewhere; `window.ATO_API_BASE_URL` can override it. The browser stores opaque bearer tokens in `localStorage`, which increases exposure if a page has an XSS flaw.
- The request logging filter records method, request path, status, and duration; it omits headers, query strings, and bodies. Production application logging is `INFO`. Log rotation, retention, and live log access controls are not defined here.
- A source scan found no AWS access-key or private-key pattern. This is a pattern check, not proof that every secret type is absent; do not commit local environment files or credentials.
- `APP_RECOVERY_EXPOSE_TEST_CODE=true` is not sufficient to expose codes with the `prod` profile: the controller now suppresses test-code responses whenever `prod` is active. This is covered by the new focused regression test.
- Duplicate registration is rejected before creating the user. Tenant-scoped authorization and bearer-session checks are implemented and covered by existing automated tests; AWS runtime behavior has not been tested.

## Database migration coverage

The JPA entities map to these eight tables:

| Table | Key mapped details and constraints |
|---|---|
| `tenants` | UUID string ID, name, unique slug, string status, creation time |
| `roles` | Role name primary key and optional description |
| `users` | Tenant and role many-to-one foreign keys, globally unique email, BCrypt hash, account state and login/password timestamps |
| `sessions` | User foreign key, tenant ID, unique SHA-256 token hash, device/network fields, expiry and revocation state |
| `recovery_requests` | User foreign key, tenant ID, status, code hash, expiry, attempt count and lifecycle timestamps |
| `incidents` | Tenant/user IDs, type, severity, score, status and lifecycle timestamps; IDs are scalar fields, not JPA relationships |
| `risk_assessments` | Score breakdown, category, evidence, model version, explanation, signals, decision; two declared tenant/time indexes |
| `security_events` | Nullable tenant/user IDs, event type, timestamp, severity and safe description |

Enum-valued fields are stored as strings, with column lengths from the entity annotations. `Instant` fields use `DATETIME(6)`, matching Hibernate 6's MySQL mapping. The migration preserves the global email uniqueness and explicit JPA relationships; it does not invent cross-tenant foreign keys for scalar ID fields. The older [`database/schema_draft.sql`](database/schema_draft.sql) is not a migration and is not applied. See [Hibernate 6 temporal mappings](https://docs.jboss.org/hibernate/orm/6.6/introduction/html_single/Hibernate_Introduction.html#basic-date-time).

`V1__create_initial_schema.sql` creates the listed tables and annotated indexes/constraints for a fresh database. This SQL was reviewed against the entity annotations, but it was not executed against MySQL or MariaDB, so **fresh initialization is not yet verified**. No automated integration test was practical without an accessible isolated MySQL instance; existing tests run with Flyway disabled and do not validate this script.

For an existing schema, automatic baseline remains disabled. First take a backup and verify restoration, then compare every table/column/type/nullability/default/index/unique constraint/foreign key to V1. If and only if the existing schema is equivalent, a separate operator can explicitly run Flyway `baseline` at version 1 using a protected config file. V1 is then skipped; future migrations can run on startup. This changes the existing database's migration metadata and must wait for owner approval. A mismatching schema needs a reviewed forward migration and data-preservation plan; do not baseline it or run V1 over it.

## Deployment requirements

1. **Database schema (critical blocker):** a versioned initial Flyway migration now exists and production runs with `ddl-auto=validate`, but neither the migration nor the actual local schema was verified against MySQL. `database/init.sql` creates only a database and local development user. Verify V1 on a separate fresh MySQL database before deploying. Do not switch production to automatic schema updates as a shortcut.
2. **Runtime and resources:** use Java 17 or a verified compatible Java runtime; confirm available memory and disk are sufficient for the Spring Boot application, MariaDB, and logs on the selected EC2 instance. The fresh JAR is about 60 MiB before runtime memory and database storage.
3. **Secrets and service:** configure the four required environment values through a protected systemd environment file. Confirm the unit points to the deployed JAR, runs as a restricted service user, restarts on failure, and does not expose environment values in status output.
4. **Database/network:** use a dedicated database account with only the required database permissions. Keep MariaDB private and permit port 3306 only from the application host/security group. Permit SSH only from a trusted administrative address; expose HTTP/HTTPS as needed for Nginx.
5. **Frontend/proxy:** serve the existing `frontend/` files through Nginx, proxy `/api` to `127.0.0.1:8080`, set the exact HTTPS origin in `APP_CORS_ALLOWED_ORIGINS`, and test health through both localhost and the public hostname after TLS is configured.
6. **Recovery:** no email/SMS delivery provider is configured. With test-code exposure suppressed in production, users cannot receive a self-service verification code. Do not present recovery as operational until a real delivery provider and rate limiting are implemented and tested.
7. **Operations:** configure monitoring, disk/log retention, database backup, and a restoration rehearsal before relying on the service. A backup file or EBS snapshot alone is not evidence of a successful restore.

## Remaining blockers

### Critical

- Fresh schema creation by V1 and Hibernate `validate` remain unverified on MySQL; the actual existing local schema could not be read. AWS staging must wait for a successful isolated MySQL migration/validation run and a read-only comparison of any existing database before adoption.

### High

- Login and recovery-request rate limiting are absent. Recovery verification has a per-request attempt limit, but no real email/SMS delivery exists.
- Java 17 runtime execution has not been verified; tests/build ran on Java 24 using Java 17 compilation compatibility.
- No trustworthy labeled dataset or real-world precision/recall/F1 evaluation exists. Keep the anomaly model in shadow mode; its anomaly score is not a probability.
- Bearer tokens are held in browser `localStorage`; deployment should use a restrictive CSP and review frontend XSS exposure.
- HTTPS, Nginx reverse proxy, live CORS, monitoring, and backup restoration have not been verified.

### Medium

- No deployable Terraform resources, systemd unit, Nginx configuration, deployment script, monitoring policy, or backup-retention policy is present in this repository. Existing AWS files and resources must be inspected manually.
- Local MySQL-backed browser verification was not repeated in this audit. Manual checks reported earlier by the owner are not a substitute for automated integration coverage.
- The local MySQL service and its actual application schema were inaccessible in this session. Use the documented read-only commands to inspect its tables before relying on local schema compatibility.
- ML profile training and false-positive behavior need representative, privacy-safe evaluation before any enforcement change.

## AWS resources to inspect manually

No live resource state was inspected. Before deployment, verify the AWS account and region; EC2 instance state/type/AMI/Java/memory/disk; attached EBS volumes and snapshots; security-group ingress/egress; public IPv4 or DNS; existing MariaDB host/version/database/user/schema; current systemd unit and environment-file permissions; Nginx sites and TLS certificate; domain/DNS ownership; monitoring/alarms; backup retention and restore procedure; and any existing billing budget or alerts.

## Cost considerations

The region, instance uptime, volume size, snapshot retention, traffic, taxes, and existing credits are unknown, so the exact monthly total cannot be determined offline. As an illustration only, AWS lists Linux `t3.micro` at **$0.0104/hour** in US East (about **$7.59 for 730 hours**) and a public IPv4 address at **$0.005/hour** (about **$3.65 for 730 hours**). At the listed gp3 rate of $0.08/GB-month, an 8 GB volume adds about **$0.64/month**, making this simple example about **$11.88/month** before snapshots, data transfer, domain registration, taxes, or other usage. This exceeds the project's $5/month target. Confirm the actual region and configuration in the [AWS Pricing Calculator](https://calculator.aws/) before any paid change. See AWS [T3 pricing](https://aws.amazon.com/ec2/instance-types/t3/), [VPC public IPv4 pricing](https://aws.amazon.com/vpc/pricing/), and [EBS gp3 pricing](https://aws.amazon.com/ebs/general-purpose/).

## Exact next commands

These are prepared for a later, approved manual deployment. No command below was run against AWS, and placeholders must be replaced locally without sharing secrets.

Build locally from the repository root (the same Java 24 setup used for the verified build):

```powershell
# Run this from the repository root.
Set-Location .\backend
mvn "-DargLine=-javaagent:C:\Users\MANVI\.m2\repository\org\mockito\mockito-core\5.17.0\mockito-core-5.17.0.jar" package
```

After manually verifying the AWS account, target host, database schema, access rules, and approval to deploy, copy the artifact and inspect the existing service configuration:

```powershell
scp .\target\ato-containment-backend-0.1.0-SNAPSHOT.jar ec2-user@<EC2_DNS>:/home/ec2-user/ato-containment-backend.jar
ssh ec2-user@<EC2_DNS>
sudo systemctl cat ato-containment
sudoedit /etc/ato-containment/ato.env
```

The protected environment file must contain `SPRING_PROFILES_ACTIVE=prod`, `DB_URL=jdbc:mysql://<PRIVATE_DB_HOST>:3306/ato_db`, `DB_USERNAME=<DEDICATED_DB_USER>`, `DB_PASSWORD=<SECRET>`, and `APP_CORS_ALLOWED_ORIGINS=https://<YOUR_DOMAIN>`. Set the actual `ExecStart` JAR path in the existing systemd unit to match the copied artifact, then, only after the schema and values have been reviewed:

```bash
sudo systemctl daemon-reload
sudo systemctl restart ato-containment
sudo systemctl status ato-containment --no-pager
curl -fsS http://127.0.0.1:8080/api/health
sudo nginx -t
curl -fsS https://<YOUR_DOMAIN>/api/health
```

Do not enable public traffic until the external HTTPS check passes and the recovery, throttling, database, logging, and rollback limitations above have been addressed for the intended staging scope.

## Files changed in this audit

- `backend/src/main/java/com/ato/containment/controller/RecoveryController.java` — prevent test-code exposure under the `prod` profile.
- `backend/src/test/java/com/ato/containment/controller/RecoveryControllerProductionProfileTest.java` — regression coverage for that production-profile guard.
- `backend/pom.xml`, production/default properties, and `backend/src/main/resources/db/migration/V1__create_initial_schema.sql` — Flyway dependency, profile behavior, and fresh schema migration.
- `README.md`, `docs/02-architecture-and-modules.md`, `docs/04-database-design.md`, and `database/schema_draft.sql` — current migration and schema guidance.
- `AWS_STAGING_READINESS_REPORT.md` — this report.
- `PROJECT_COMPLETION_TRACKER.md` — current test/build and readiness status.

No SQL mutation, AWS resource change, Git-history change, or remote-branch change was run. The earlier Maven `clean` attempt failed at the MySQL data-directory path; this audit did not retry it. No commit or push was made.
