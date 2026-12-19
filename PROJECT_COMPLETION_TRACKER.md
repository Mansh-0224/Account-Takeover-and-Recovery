# Project Completion Tracker

## Current update — 19 December 2026

### Completed in this review

- Starting checkout was clean on `main` at `2e4ab70`, matching `origin/main` by status. No commit or push was made.
- Full Maven suite: **119 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS** on Java 24.0.2 with `--release 17`. A Java 17 runtime is not installed in the searched Java directories.
- Frontend `node --check` passed for 16 JavaScript files. Backend and frontend Vercel JSON files parsed successfully. GitHub Actions workflow YAML parsed successfully with PyYAML.
- Built `backend/target/ato-containment-backend-0.1.0-SNAPSHOT.jar`: 63,548,571 bytes; SHA-256 `ED472AE85D57F35C4166032410538C3FA7C46C816FA19AD06A964D7B7148D723`.
- Corrected backend Vercel container service entrypoint to `Dockerfile.vercel`; not redeployed.
- Production now selects an unavailable recovery provider until delivery exists; failed delivery leaves the account unchanged. Recovery state transitions are transactional. Added a regression test.
- Security-event application logs no longer include tenant ID, user ID, or IP address. Database audit records are unchanged. Health failures log only the exception class.
- Session and password-change logs omit IDs and device/network details; UUID path segments are masked in request logs and API error paths. Added regression tests for path masking. Runtime deployed-log redaction remains unverified.
- Added optional Terraform for SSM instance role preparation, CloudWatch logs/alarms, SNS, CloudTrail/EventBridge, and private S3 exports; creation switches default off. Added a no-deploy CI workflow and AWS architecture/deployment/security/cost/backup/monitoring/verification documentation.
- Read-only AWS inventory confirmed a running `t3.micro` with status checks `ok`, no role/SSM registration, and no CloudTrail, CloudWatch alarms/logs, SNS topics, S3 buckets, EBS snapshots, AWS Backup plans, SSM parameters, Secrets Manager secrets, CloudFront, Route 53, ACM, API Gateway, or WAF resources in the queried scope. GuardDuty is unverified due to `SubscriptionRequiredException`. No AWS writes occurred.

### Remaining gaps

- No login or recovery-request rate limiter. Safe proxy/client identification and durable shared enforcement must be designed before adding one.
- No real email/SMS recovery delivery; the production path now fails closed without changing account status. No medium-risk step-up challenge workflow.
- ML remains advisory and lacks trusted labeled data. The existing synthetic probe still reports one false positive out of one benign scenario; this is not an accuracy estimate.
- Java 17 runtime test, Terraform format/validate, Checkov, Docker build, MySQL/TiDB integration, and browser end-to-end checks were not run here. Terraform CLI, Checkov, AWS CLI, and a running Docker daemon are unavailable; Java 17 was not found.
- Current Vercel configuration, EC2 site/API, production DB, TiDB restore, CloudWatch/SNS, CloudTrail/EventBridge, and S3 backup/restore require owner verification. The AWS inventory did not modify any resource.
- Existing AWS spend and TiDB/Vercel charges must be reviewed; the reported $5/month target is not guaranteed by the current always-on EC2 design.

### Test/verification details

- First `mvn -B test` attempt stalled during Mockito self-attachment under Java 24. Rerunning with the locally installed Mockito 5.17.0 jar as a Surefire Java agent completed successfully; project dependencies/configuration were not changed for this workaround.
- `mvn -B -DskipTests package` completed successfully and produced the fresh JAR noted above.
- Docker build was not run because the local Docker daemon was unavailable. Terraform/Checkov checks were not run because the CLIs are unavailable.
- No production deployment, DB migration, AWS modification, DNS change, commit, or push was performed.

---

Last reviewed: 11 December 2026

## Verification completed

- Confirmed the checkout was clean on `main` at `6c0bfe2`, matching `origin/main`, before this audit. No commit or push was made.
- Latest complete Maven package build: **114 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. It ran under Java 24.0.2 with Java 17 release compatibility; a Java 17 runtime was not verified.
- Added Flyway 11.7.2 using Spring Boot 3.5.0 dependency management, plus a V1 MySQL schema migration. Flyway is disabled in the default development profile and enabled in `prod`; automatic baseline is disabled and Hibernate schema validation remains enabled.
- Reviewed V1 against all eight current JPA entities, their string enums, declared unique constraints, relationships, and risk-assessment indexes. A MySQL server/schema was not accessible, so migration execution and existing-schema comparison remain unverified.
- Built `backend/target/ato-containment-backend-0.1.0-SNAPSHOT.jar` (62,819,108 bytes; SHA-256 recorded in `AWS_STAGING_READINESS_REPORT.md`).
- `mvn clean package` could not delete the locked `backend/target/ato-runtime-db/#innodb_redo` path. No cleanup retry was made; `mvn package` without `clean` passed.
- Ran `node --check` on all 15 JavaScript files under `frontend/assets/js`; all passed.
- Ran `git diff --check`; it reported no whitespace errors. Git printed its existing LF-to-CRLF warnings for the modified README and test files. No Git line-ending configuration was changed.
- Reviewed the authentication, registration, session, recovery, containment, token-replay, risk, and frontend integration paths and the project setup/configuration documentation.

## Local checks reported by the project owner

- Registration, login, account history, session operations, database consistency queries, tenant isolation, recovery, replay-triggered containment, audit-log display, risk/ML display, and the dashboard/incident/containment page smoke checks were reported as passing against the running local MySQL-backed application.
- An earlier incident workflow returned HTTP 500 when registering an email already present in the database. The duplicate-email pre-check and regression test are present, and the current full backend suite passes. Restart the local backend before rechecking the live registration workflow.

## Checks still blocked or incomplete

- MySQL, backend, and frontend were not listening on ports 3306, 8080, and 5500 in this execution environment. Therefore the health endpoint, MySQL-backed registration/authentication, database relationships, and browser workflows could not be verified here.
- Frontend scripts call the backend APIs, including the account-detail event history and session panels. JavaScript syntax is verified, but live API rendering and browser authorization behavior remain unverified.
- Login failures increment a counter, but the application has no effective login rate limit or temporary lockout. Recovery verification has an attempt limit per request, but there is no application-wide recovery-request rate limit.
- Recovery uses a local verification provider; there is no configured email or SMS delivery. Test-code exposure is disabled by default and must remain disabled in a public deployment.
- The replay detector treats a recent same-session device or IP change as a replay signal. This is a narrow heuristic, not proof that a revoked token was reused; test IP changes carefully to avoid false containment.
- The behavioral One-Class SVM remains in shadow mode. Current tests establish behavior only; there is no trustworthy labeled dataset or verified real-world precision/recall/F1 evaluation. The previously observed synthetic weekly-login false positive remains an evaluation concern.
- No Terraform resources are defined. AWS deployment, HTTPS, monitoring, EBS snapshots, and restoration have not been verified or changed.

## Requirement status

| Area | Status | Evidence and remaining work |
|---|---|---|
| Registration | Partially verified | Controller and regression tests cover tenant creation, first administrator, duplicate/invalid registration paths. MySQL persistence, BCrypt records, and rollback consistency need a live DB test. |
| Authentication | Partially verified | Automated tests pass and source enforces account status and protected-route authentication. Live login, tenant association, expired-token behavior, and administrative authorization need API/browser checks. |
| Session management | Partially verified | Session service and security regression tests pass. Verify real database updates, token reuse rejection, and tenant scoping against a running MySQL-backed app. |
| Account history | Partially verified | Account page requests backend events and session data. Confirm rendered account-specific results and access denial in a browser. |
| Token replay | Partially verified | Detector and resolver tests pass. Runtime concurrency and false-positive behavior are unverified; the detector uses device/IP mismatch in a recent-session window. |
| Tenant isolation | Partially verified | Tenant-scoped service/controller tests pass. Verify live requests across two separately registered tenants. |
| Recovery security | Incomplete | Service/controller tests pass; codes are hashed and expire, and verification attempts are capped. Real delivery and request throttling are absent; perform live recovery and session-invalidation checks. |
| Brute-force protection | Incomplete | Failed logins are recorded, but no login throttling/lockout was found. Implement and test a bounded policy before public use. |
| Containment and incidents | Partially verified | Unit/service coverage passes. Full risk-to-containment-to-recovery workflow and concurrent behavior need integration verification. |
| Security logging | Partially verified | Event-writing paths and tests exist. Verify persisted tenant/event relationships and ensure no credentials or tokens enter logs during runtime checks. |
| AI/ML detection | Partially verified | Local One-Class SVM/risk integration tests pass; model is advisory/shadow-only. No real-world accuracy evidence exists. |
| Explainable assessments | Partially verified | Risk responses and page rendering are implemented and covered by automated tests. Verify returned evidence and tenant/role restrictions through live APIs. |
| Frontend integration | Partially verified | All 15 JavaScript files pass syntax checks; key pages use backend APIs. Browser workflows, error states, and API base URL/CORS need live checks. |
| Automated testing | Pass for current suite | 114 Maven tests passed under Java 24; 15 JavaScript syntax checks passed. Java 17 runtime compatibility was not checked. Live MySQL/browser checks were reported by the owner, but were not rerun in this audit. |
| AWS deployment | Not implemented/verified | `terraform/README.md` confirms no resources are defined. No AWS resources were inspected or modified. Flyway V1 still needs a fresh MySQL test before staging. |
| HTTPS | Not verified | Requires an approved domain/certificate and an externally verified HTTPS endpoint. |
| Monitoring | Not verified | No live monitoring configuration was verified. |
| Backup and restoration | Not implemented/verified | No verified database restore or EBS snapshot recovery workflow exists in the repository. |
| Documentation | Partially verified | Setup, API, architecture, database, test, and Terraform documentation files exist. README and two test files have pre-existing unstaged changes; review before committing. |

## Next actions

### My actions

1. Start MySQL, Spring Boot, and the static frontend in separate local terminals. Confirm `http://localhost:8080/api/health` reports both service and database as `UP`, then open `http://localhost:5500`.
2. Run the registration, login, account history, and session checks using two separate organizations. Do not paste bearer tokens, passwords, or password hashes into chat.
3. Confirm the final behavior and decide the intended login rate-limit policy before enabling public access.

### Further coding work

1. Add and test login throttling/temporary lockout with safe behavior for unknown accounts and legitimate users.
2. Add recovery-request rate limiting and integrate a real verification delivery provider before representing self-service recovery as production-ready.
3. Evaluate and reduce the weekly-login false positive using trustworthy labeled data; keep ML in shadow mode until measured results support enforcement.
4. Add/execute database-backed and browser end-to-end tests for registration, tenant boundaries, history, session revocation, recovery, and containment.
5. Test with Java 17 and update the README/tracker with only observed results.

### AWS actions

1. Review the existing AWS account, domain, budget, and deployment choices before preparing infrastructure. No live changes have been made.
2. After approval, prepare and validate environment-based secrets, database/network restrictions, service and reverse-proxy configuration, HTTPS, health checks, rollback, monitoring, and a tested backup/restore procedure.

## Current workspace state

The readiness work added a production-profile recovery-code guard, its regression test, Flyway dependencies, a V1 schema migration, and migration setup guidance. See `AWS_STAGING_READINESS_REPORT.md` for the earlier data-directory finding and migration limitations. No AWS resource was modified; no commit or push was made.

## Vercel backend deployment preparation — 2026-12-16

- The owner reports that a TiDB Cloud Starter resource has been created. No connection credentials were shared or stored in the repository.
- Added a Java 17 Vercel container build, Vercel container project configuration, and ignore files that exclude build output, environment files, and key material.
- Added the Flyway TiDB community adapter 10.26.3, aligned the Flyway engine to 11.9.0 as indicated by the adapter's parent POM, and enabled community database support in the production profile. The adapter and engine versions are separate properties. This still requires an actual Maven build and TiDB migration test.
- `git diff --check` reported no whitespace errors. It emitted the repository's existing LF-to-CRLF warning for the two edited text files.
- Initial local test attempts were blocked by the agent environment's Maven-cache permissions and network restrictions. The owner then ran `mvn -U test`; the first attempt exposed incorrect Flyway core/mysql 10.26.3 coordinates. The POM was corrected to Flyway engine 11.9.0 with the TiDB adapter 10.26.3, and the owner reports the rerun completed with BUILD SUCCESS.
- The first Vercel backend request failed because Flyway's schema history contained a failed V1 row alongside a successful V1 row. The owner confirmed all eight application tables existed, removed only the failed history entry, and then verified `/api/health` returned HTTP 200 with both service and database UP. This verifies a successful health request after the history cleanup; full TiDB schema/data consistency checks remain outstanding.
- Updated `frontend/vercel.json` to route `/api/:path*` to `https://ato-containment-backend.vercel.app/api/:path*`; the owner redeployed the existing Vercel frontend project.
- Backend is deployed at `https://ato-containment-backend.vercel.app`; the owner verified HTTP 200 from both backend `/api/health` and frontend-proxied `/api/health`, with service and database UP after repairing the failed Flyway history entry. The V1 migration and Hibernate schema validation have therefore completed successfully against the new TiDB database. Existing EC2 database/data remain untouched.

## Security, backup, monitoring, and ML review — 2026-12-16

- The owner reports that fresh-account checks against the new TiDB database are complete. No credentials or user data were requested or copied.
- Added `BehavioralAnomalySyntheticEvaluationTest`, a generated-data probe for a routine weekly login and an eight-hour time shift. The actual result was TP=1, FP=1, TN=0, FN=0 (precision 0.500, recall 1.000, F1 0.667, false-positive rate 1.000 across only two cases). This is not a meaningful accuracy estimate; it reproduces the weekly-login false-positive and confirms the model must remain advisory/shadow-only.
- Added `docs/07-operations-security-and-ml-evaluation.md` describing the current Vercel + TiDB hosting, application security gaps, backup/restore rehearsal steps, monitoring signals, and AWS services that may be considered later.
- The owner reports the TiDB Backup page now lists a successful backup started 2026-12-17 07:01 UTC, expiring 2026-12-18 07:01 UTC. Daily backup creation and one-day retention are verified from the console report. Restore remains untested; verify restore to a separate test instance is available without paid usage before starting. Do not enable a spending limit without reviewing billing implications.
- CloudWatch does not monitor the current Vercel/TiDB deployment. Provider dashboards and quotas need manual review; no AWS monitoring resources were created or changed.
- Source review still finds no login throttling or recovery-request rate limit. A safe shared limit needs trusted client identification and durable/atomic enforcement across serverless instances; an in-process counter is not an adequate production fix. Real recovery delivery and real-world ML validation also remain outstanding.
- The full Maven suite now passes: 116 tests, 0 failures, 0 errors, 0 skipped, under the installed Java 24.0.2 runtime. Test compilation targets Java 17 (`--release 17`); a Java 17 runtime is not installed/verified here. To run Mockito tests in this environment, Maven was given the local Mockito 5.17.0 jar as a Surefire `-javaagent`; this did not modify project build files.
- `RiskEngine` now keeps the ML output and explanation in shadow mode while excluding the ML anomaly score from the final enforcement score. Added a regression test to prevent ML-only anomalies from raising risk or changing an allow decision under shadow mode.
