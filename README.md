# Account Takeover Containment and Recovery Service

Project exploring account takeover detection, account containment, and account recovery for small SaaS applications with limited security staff.

## Project status and technology

The local application uses Java 17, Spring Boot 3.5, Maven, MySQL, and Spring Data JPA. Its browser interface is built with HTML, CSS, and JavaScript; it is not a separate frontend framework.

Implemented backend features include tenant-scoped accounts, opaque bearer-token sessions, explainable login rules, a local unsupervised anomaly model, replay response, database-backed security events, incident management, account containment, and self-service recovery. The anomaly model uses Tribuo's one-class SVM with a rolling per-account profile. It is advisory in the default shadow mode; no external AI service or supervised classifier is used. There is no trusted geolocation provider, no email/SMS recovery delivery, and no enforced step-up challenge. Optional AWS infrastructure is prepared in Terraform but has not been applied. EBS snapshot recovery, refresh-token rotation, and a separate audit-log service are not implemented.

## Authentication, sessions, and tenant access

- Registration creates a new tenant and its first tenant admin. Passwords must be at least eight characters and are hashed with BCrypt.
- Successful login or registration creates a 256-bit random opaque bearer token. The server returns the raw token once and stores only its SHA-256 hash in the database. Tokens are not JWTs; there is no refresh-token endpoint.
- Authenticated API requests send `Authorization: Bearer <sessionToken>`. The server resolves the session, user, tenant, and role from the stored token hash, and checks that the session is active and unexpired. Sessions expire after 24 hours.
- The browser frontend stores the bearer token in `localStorage`. This remains a production security limitation because an XSS flaw could expose an active session.
- Users can list and revoke their own sessions, log out of the current session, or log out everywhere. Password changes verify the current password, require a new password of at least eight characters, keep the current session, and revoke the user’s other sessions.
- Disabled, contained, and recovery-in-progress accounts cannot log in. Tenant identity is resolved from the session, not a tenant ID supplied by the caller. User records are tenant-scoped; a cross-tenant user ID returns 404. User changes, incident lifecycle actions, and recovery-history access require a tenant or security admin.

## Risk detection and security events

The risk engine combines deterministic rules with a local Tribuo 4.3.2 one-class SVM. It builds a tenant-scoped profile from up to 100 recent successful logins recorded with no risk signals. The direct profile-deviation term measures device and network familiarity; the SVM learns UTC login-hour, weekday, and interval patterns to reduce overlap between weighted components. The default minimum is 20 trusted samples; before that, model status is unavailable and the login path falls back to deterministic rules. The model output is shown as a coarse 0 or 100 anomaly score, not an account-takeover probability.

The default final score is `70% rules + 20% profile deviation + 10% model anomaly`, with configurable weights normalized by the backend and a final 0–100 clamp. The API provides a separate four-way category, evidence-quality label, explanations, and recommended action. In shadow mode, ML evidence changes the assessment score but not the login action. Deterministic high-risk rules and token replay retain their existing protections; optional ML-assisted containment is off by default and requires strong rule evidence. No real-world accuracy is claimed because there is no trustworthy labelled attack dataset. See [risk workflow](docs/03-ato-workflow.md) and [API configuration](docs/05-api-design.md).

- New `X-Device-Id` identifier: +20
- Three or more accumulated failed logins: +20
- Password changed within the previous 10 minutes: +30
- Three or more existing active sessions: +25
- Session token reused from a different device or IP within 10 minutes: +50
- Device/network familiarity deviation: contributes to the separate weighted profile score. `BEHAVIORAL_ANOMALY` is an advisory model signal, not an extra rule-point bonus.

Scores below 30 are LOW, 30-59 MEDIUM, and 60 or higher HIGH. LOW logins proceed. MEDIUM logins proceed with stepUpRequired flagged in the response; no challenge is enforced. A deterministic rule subtotal of 60 or higher blocks login and triggers containment. A HIGH assessment caused by weighted ML/profile evidence alone does not block login in default shadow mode. Token replay follows its separate deterministic revoke-and-contain path. The replay check runs before session activity time and device/IP context are updated.

Every assessment explanation includes the rule subtotal, profile familiarity observations, temporal model status/output, approximate weighted contributions, and the evidence source. Raw device identifiers, IP addresses, and model thresholds are not included in the user-facing explanation.

The security-event types recorded by the application are `LOGIN_SUCCESS`, `LOGIN_FAILURE`, `SESSION_CREATED`, `SESSION_REVOKED`, `PASSWORD_CHANGED`, `RECOVERY_STARTED`, `RECOVERY_FAILED`, `RECOVERY_COMPLETED`, `ATO_DETECTED`, `ACCOUNT_CONTAINED`, and `TOKEN_REPLAY`. `GET /api/security-events` is scoped to the caller’s tenant and supports `userId`, `eventType`, `severity`, `from`, and `to` filters, plus pagination (`page` defaults to 0; `size` defaults to 25 and is capped at 100). The Audit Logs page displays these security events; it is not backed by a separate audit-log table.

Request logging records the method, sanitized request path, response status, and duration. UUID path segments are masked, and headers, query strings, and request bodies are omitted. Session lifecycle and password-change application logs do not include account/session IDs, device identifiers, or IP addresses.

## Incidents, containment, and recovery

Incidents are database-backed. Allowed lifecycle transitions are `OPEN → INVESTIGATING`, `OPEN → CONTAINED`, `INVESTIGATING → CONTAINED`, `CONTAINED → RECOVERED`, and `RECOVERED → CLOSED`. High-risk login and token-replay detection automatically revoke active sessions, set the account to `CONTAINED`, record security events, and open or update an incident. Recovery completion moves contained incidents for that account to `RECOVERED`.

The incident endpoint `POST /api/incidents/{id}/contain` changes the **incident status**. Tenant/security admins can also manually contain an active same-tenant account through `POST /api/containment/users/{userId}`; the endpoint locks the account, revokes active sessions, records a security event, and opens or updates the incident. There is no manual account-release endpoint.

Self-service recovery uses a six-digit code tied to a UUID recovery-request ID. The code is stored as a SHA-256 hash, expires after 15 minutes, and five incorrect verification attempts fail that request and record a recovery-abuse incident. The five-attempt limit is per request; starting a newer request expires an older pending request, and no request-rate limiter is configured. Verification and completion persist their state changes transactionally; a completed request cannot be completed again. Completion requires a verified, unexpired request and a new password of at least eight characters. It activates the account, clears its failed-login count, revokes all existing sessions, updates contained incidents, records the recovery event, and creates a new session. Recovery history is restricted to tenant/security admins and the caller’s tenant.

No email or SMS delivery provider or recovery-request rate limiter is configured. The local provider returns a test code only when `APP_RECOVERY_EXPOSE_TEST_CODE=true`; with the flag off, it does not deliver a message. In the production profile, a fail-closed provider reports delivery unavailable until a real provider is configured, so a request returns the generic response and does not create a recovery request or change account status. By default, `/api/recovery/request` returns the same generic response for matching and non-matching emails and includes neither a request ID nor a code. If the test-code flag is enabled outside the production profile, a request for a matching, non-disabled account returns its request ID and local test code; unknown and disabled accounts still receive the generic response. This opt-in reveals account existence and must only be used on a private local development machine, never in a public or production environment. Treat a recovery-request ID like a bearer credential.

## Frontend coverage

The login and registration forms call the backend. The Users, Sessions, Risk Detection, Incidents, Containment, Recovery, and Audit Logs pages load backend data. The dashboard metrics, recent events, risk overview, and incident list are loaded from tenant-scoped APIs; assessment totals follow the caller’s authorized assessment history. The Containment page lists accounts and incidents in the caller’s tenant and offers a role-checked manual containment action. The Risk Detection page shows assessment history, model/profile detail for authorized admins, and a score trend from recorded assessments. The self-service forgot-password flow uses the recovery API. Account detail shows recorded login events and, for administrators, active same-tenant sessions. Illustrative content on sign-in and registration pages is explanatory only.

## Requirements

- JDK 17 or newer
- Maven 3.9 or newer
- MySQL 8
- Python 3 or another local static-file server for the frontend
- A modern browser

## Local setup

1. Start MySQL. From the repository root, initialize the local database and development user:

   ```bash
   mysql -u root -p < database/init.sql
   ```

   In Windows PowerShell, run through Command Prompt: `cmd /c "mysql -u root -p < database/init.sql"`. The script creates `ato_db` and the sample local user `ato_user` with password `ato_password`. These credentials are for a disposable local database only; change them before any broader use.

2. Start the backend from the `backend/` directory:

   ```bash
   mvn spring-boot:run
   ```

   The API listens on `http://localhost:8080`. Configure `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` as process environment variables when overriding the local defaults in `application.properties`. Spring Boot does not load `.env` automatically; `.env.example` lists the variables.

   For normal use, start it with the command above. To exercise self-service recovery locally, use this startup command instead, setting the opt-in before Spring Boot starts. In PowerShell, from the project root:

   ```powershell
   $env:APP_RECOVERY_EXPOSE_TEST_CODE = "true"
   cd backend
   mvn spring-boot:run
   ```

   Omit the environment-variable line for normal runs. Never enable test-code exposure on a public host.

3. In another terminal, serve the frontend:

   ```bash
   cd frontend
   python -m http.server 5500
   ```

   Open `http://localhost:5500/login.html`. The backend’s default CORS configuration permits this origin. `http://localhost:5500/index.html` checks the backend and database health.

The application initializes only the required role records. It does not create sample tenants, user accounts, or shared-password logins. Register an organization and its first administrator from the registration page.

Local development uses Hibernate `ddl-auto=update` and keeps Flyway disabled to preserve existing development database behavior. The `prod` Spring profile requires explicit database and CORS environment variables, runs versioned SQL migrations under `backend/src/main/resources/db/migration/`, then uses `ddl-auto=validate`. A fresh schema starts at migration V1. Existing non-empty databases are not auto-baselined: inspect the schema, take and verify a backup, and baseline at version 1 only after confirming it matches V1. No migration has been applied to the local or AWS database in this audit, and fresh-database execution still needs an isolated MySQL integration check.

### Deployment configuration

For a deployment behind HTTPS, set `SPRING_PROFILES_ACTIVE=prod`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `APP_CORS_ALLOWED_ORIGINS`. Set the API origin once in `frontend/assets/js/deployment-config.js` when the frontend and API use separate hosts; if Nginx serves both from one origin and proxies `/api`, the default is same-origin. Keep credentials in the host's secret manager or service environment, never in source files. The production profile disables sample data and test-code exposure, validates the schema, and keeps ML in shadow mode.

The project is not yet ready for unrestricted public production use: account-recovery delivery has no email/SMS provider, the bearer token is stored in browser `localStorage`, and there is no distributed login/recovery rate limiter. AWS infrastructure configuration is prepared but all optional Terraform integrations are disabled and unapplied. AWS monitoring, SSM access, database exports, HTTPS/domain setup, and production browser workflows must be verified before an AWS launch.

## API and design references

Authenticated requests use `Authorization: Bearer <sessionToken>`. The route list, roles, request filters, and response behavior are in the [API reference](docs/05-api-design.md). Health, registration, login, logout, and the public self-service recovery routes do not require a valid bearer token. Logout revokes a supplied valid token when present; other protected routes require authentication, with the administrative actions described above restricted by role.

| Area | Main routes |
|---|---|
| Health | `GET /api/health` |
| Authentication | `POST /api/auth/register`, `POST /api/auth/login`, `POST /api/auth/logout`, `POST /api/auth/logout-all`, `GET /api/auth/me`, `PUT /api/auth/password` |
| Tenant and users | `GET /api/tenants/me`; `GET/POST /api/users`, `GET/PUT/DELETE /api/users/{id}`, admin-only `GET /api/users/{id}/sessions`; `POST /api/containment/users/{userId}` |
| Sessions | `GET /api/sessions`, `DELETE /api/sessions/{id}`, `DELETE /api/sessions` |
| Risk and security events | `GET /api/risk-assessments`, `GET /api/risk-assessments/{id}`, `GET /api/risk-intelligence/model-health`, `GET /api/risk-intelligence/users/{userId}/profile`, `GET /api/security-events` |
| Incidents | `GET /api/incidents`, `GET /api/incidents/{id}`, `POST /api/incidents/{id}/investigate`, `POST /api/incidents/{id}/contain`, `POST /api/incidents/{id}/recover`, `POST /api/incidents/{id}/close` |
| Recovery | `POST /api/recovery/request`, `GET /api/recovery/{id}/status`, `POST /api/recovery/{id}/verify`, `POST /api/recovery/{id}/complete`, `GET /api/recovery/admin?userId=...` |

Project design documents:

- [Documentation index](docs/README.md)
- [Actors and scope](docs/01-actors-and-scope.md)
- [Architecture and modules](docs/02-architecture-and-modules.md)
- [ATO workflow](docs/03-ato-workflow.md)
- [Database design](docs/04-database-design.md)
- [API reference](docs/05-api-design.md)
- [Threat scenarios](docs/06-threat-scenarios.md)
- [Terraform status](terraform/README.md)

The database design document is a design draft; `database/schema_draft.sql` is not the runtime schema. The runtime production schema uses versioned Flyway SQL migrations; the local profile keeps Flyway disabled. Terraform defines optional AWS integrations with all switches disabled by default; no AWS resource is managed or deployed by this repository.

## Testing and manual checks

Run the backend unit and controller test suite from `backend/`:

```bash
mvn test
```

On December 19, 2026, the complete Maven suite passed 119 tests with no failures, errors, or skips. Maven ran on Java 24.0.2 and the compiler used `--release 17`; Java 17 runtime execution has not been verified. The test invocation supplied the locally installed Mockito 5.17.0 jar as a Java agent because default self-attachment stalled in this environment. All 16 frontend JavaScript files passed `node --check`. MySQL-backed browser checks have been reported as passing by the project owner but were not run in this build. The repository contains a [risk-score evaluation script](tests/ml-evaluation/README.md); no trusted labeled dataset is included and no real-world model accuracy is claimed.

With the backend running, call `curl http://localhost:8080/api/health` or run `tests/health-check.sh`. On Windows, use Git Bash for the script or run `curl.exe http://localhost:8080/api/health`. The Postman collection and **ATO Local** environment are in `tests/postman/`; import both and select that environment. The collection covers health, authentication, users/tenant isolation, sessions, security events, and risk assessments; it does not cover every incident, recovery, or risk-intelligence route.

To check tenant isolation manually, log in as a user in one tenant, use the returned session token with `GET /api/users`, then request a user ID from another tenant. That cross-tenant lookup should return 404. Automated service and controller tests cover tenant isolation, including ignoring a client-supplied `tenantId` query parameter.

## Logging and project layout

Application logs go to the console and `backend/logs/ato-containment.log` when the backend is launched from `backend/`. Request logs omit headers, query strings, and request bodies.

- `backend/` — Spring Boot API, JPA entities, services, controllers, and tests
- `frontend/` — HTML, CSS, and JavaScript interface
- `database/` — local database initialization and draft schema
- `docs/` — architecture, workflow, database, API, and threat documentation
- `tests/` — health check, Postman collection, and score evaluation script (requires trusted labels)
- `terraform/` — optional AWS integration definitions; all creation switches default to false
- `.github/workflows/` — Java, frontend, Terraform and secret verification workflow (not a production deployment workflow)

AWS deployment and security notes are in [AWS architecture](AWS_ARCHITECTURE.md), [deployment guide](AWS_DEPLOYMENT_GUIDE.md), [security integrations](AWS_SECURITY_INTEGRATION.md), [cost review](AWS_COST_REPORT.md), [backup and recovery](AWS_BACKUP_AND_RECOVERY.md), [monitoring and alerts](AWS_MONITORING_AND_ALERTING.md), and [manual verification checklist](AWS_MANUAL_ACTIONS.md).
