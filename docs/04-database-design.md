# Database Design

The application uses MySQL with Spring Data JPA and Hibernate. `database/init.sql` creates only the local database and development user. Hibernate creates or updates the entity tables using `spring.jpa.hibernate.ddl-auto=update`. `database/schema_draft.sql` is a separate design draft and is not executed by the application. There is no migration framework yet.

## Implemented tables

| Table | Current purpose |
|---|---|
| `tenants` | SaaS tenant and platform tenant records |
| `roles` | `USER`, `TENANT_ADMIN`, and `SECURITY_ADMIN` role records |
| `users` | Tenant-linked accounts, BCrypt password hash, status, failed-login count, password-change time |
| `sessions` | Tenant and user ownership, SHA-256 token hash, device/network context, expiry and revocation data |
| `security_events` | Tenant-scoped authentication, session, recovery, risk, replay, and containment events |
| `risk_assessments` | Risk score, rule and behavior components, category, event signals, decision, model version and explanation |
| `incidents` | Account security incidents and lifecycle status |
| `recovery_requests` | Hashed one-time verification code, expiry, attempts, and recovery state |

The tables do not currently include a dedicated login-event store, known-device registry, geolocation history, model registry, tenant ML settings table, supervised labels, or separate audit-log table. The model uses trusted `LOGIN_SUCCESS` rows in `security_events` as its rolling account history.

## Risk assessment changes

The current entity adds nullable or defaulted assessment detail columns for rule score, profile deviation score, risk category, evidence quality, model version, explanation, and recommended action. Existing assessment rows are retained; application startup may add the corresponding columns through Hibernate schema update. No destructive migration is defined or run by this project.

Assessment reads use tenant and user filters, backed by indexes on `(tenant_id, user_id, created_at)` and `(tenant_id, created_at)`. Admin roles can inspect tenant assessment history and same-tenant behavioral profile summaries. Ordinary users can read only their own assessments. Explanations do not include raw bearer tokens, password data, or full device/network values.

## Isolation and retention notes

The application derives the tenant from the authenticated session and uses tenant-scoped repository methods for cross-user resources. Global email uniqueness is enforced by the current user entity. Session and security-event rows store IP and device identifiers for security operations; retention and IP anonymization policies have not been implemented.

The sample database credentials in `database/init.sql` and Hibernate `ddl-auto=update` are for local development. Use a controlled, reviewed migration process and least-privilege database account before production use.
