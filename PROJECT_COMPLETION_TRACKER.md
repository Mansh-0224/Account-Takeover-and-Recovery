# Project Completion Tracker

Last reviewed: 11 December 2026

## Verification completed

- Confirmed the checkout is on `main` and tracks `origin/main`. Existing local changes are in `README.md`, `AuthControllerTest.java`, and `SessionServiceTest.java`; `frontend/package-lock.json` is also untracked. These files were preserved. This review did not commit or push anything.
- Ran the complete backend Maven suite after adding duplicate-user handling: **113 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS**. Maven ran under Java 24. Java 17 is not installed in this environment, so Java 17 compatibility was not independently checked.
- Ran `node --check` on all 15 JavaScript files under `frontend/assets/js`; all passed.
- Ran `git diff --check`; it reported no whitespace errors. Git printed its existing LF-to-CRLF warnings for the modified README and test files. No Git line-ending configuration was changed.
- Reviewed the authentication, registration, session, recovery, containment, token-replay, risk, and frontend integration paths and the project setup/configuration documentation.

## Local checks reported by the project owner

- Registration, login, account history, session operations, database consistency queries, tenant isolation, recovery, replay-triggered containment, audit-log display, risk/ML display, and the dashboard/incident/containment page smoke checks were reported as passing against the running local MySQL-backed application.
- During the incident workflow check, creating `containment-user-20261211@example.com` returned HTTP 500. The backend log showed a duplicate-email database constraint violation. The row already existed; the request did not insert a duplicate. A pre-insert duplicate check and regression test have now been added, but the currently running backend must be restarted to load the fix.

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
| Automated testing | Pass for current suite | 113 Maven tests passed under Java 24; 15 JavaScript syntax checks passed. Java 17 compatibility was not checked. The owner reports live MySQL/browser workflows passing, except for the duplicate-user create request described above. |
| AWS deployment | Not implemented/verified | `terraform/README.md` confirms no resources are defined. No AWS resources were inspected or modified. |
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

This review updated the README's test result, added duplicate-email handling to `UserService.create`, added its regression test, and updated this tracker. Existing test edits and the untracked frontend lockfile remain untouched. No database records, Git history, or AWS resources were changed.
