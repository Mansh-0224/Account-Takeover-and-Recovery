# Database Design

The application uses MySQL with Spring Data JPA and Hibernate. `database/init.sql` creates only the local database and development user. In the default profile, Flyway is disabled and Hibernate uses `spring.jpa.hibernate.ddl-auto=update` for local development. Under the `prod` profile, Flyway runs versioned SQL from `backend/src/main/resources/db/migration/` before Hibernate uses `ddl-auto=validate`. Migration V1 describes a fresh schema from the current JPA mappings; `Instant` fields use `DATETIME(6)` to match Hibernate's MySQL mapping. Execution has not yet been verified against an isolated MySQL server. `database/schema_draft.sql` is an older design draft and must not be applied to current databases.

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

## Fresh databases and existing schemas

For a fresh production database, create the database and restricted database account separately, then start the application with `SPRING_PROFILES_ACTIVE=prod`. Flyway applies V1; Hibernate validates the resulting schema. If Flyway fails or validation detects a mismatch, startup fails rather than applying Hibernate schema updates. `spring.flyway.clean-disabled=true` prevents the application's configured Flyway instance from running a clean operation.

For an existing database, Flyway's automatic baseline is disabled. Before adoption, take a database backup and verify that it can be restored. Compare every table, column, nullability, type, index, unique constraint, and foreign key with the current entity mappings and V1. Only if the existing schema matches V1 should an operator explicitly baseline it at version 1 using a separately protected Flyway configuration. Do not run V1 against a populated database. Do not enable `baseline-on-migrate` as a shortcut. No baseline or migration was applied to a database during the readiness review.

Schema inspection is read-only. Connect with a database account that can read `INFORMATION_SCHEMA` and run:

```text
mysql --protocol=tcp -h 127.0.0.1 -P 3306 -u <DB_USER> -p ato_db
```

Enter the password only at the hidden prompt. Do not put it on the command line or share it. Then run these statements at the `mysql>` prompt:

```sql
SELECT VERSION() AS server_version, DATABASE() AS selected_database;
SHOW TABLES;

SELECT TABLE_NAME, ORDINAL_POSITION, COLUMN_NAME, COLUMN_TYPE,
       IS_NULLABLE, COLUMN_DEFAULT, EXTRA
FROM INFORMATION_SCHEMA.COLUMNS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('tenants', 'roles', 'users', 'sessions',
                     'recovery_requests', 'incidents', 'risk_assessments',
                     'security_events')
ORDER BY TABLE_NAME, ORDINAL_POSITION;

SELECT TABLE_NAME, INDEX_NAME, NON_UNIQUE, SEQ_IN_INDEX, COLUMN_NAME
FROM INFORMATION_SCHEMA.STATISTICS
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('tenants', 'roles', 'users', 'sessions',
                     'recovery_requests', 'incidents', 'risk_assessments',
                     'security_events')
ORDER BY TABLE_NAME, INDEX_NAME, SEQ_IN_INDEX;

SELECT TABLE_NAME, CONSTRAINT_NAME, COLUMN_NAME,
       REFERENCED_TABLE_NAME, REFERENCED_COLUMN_NAME
FROM INFORMATION_SCHEMA.KEY_COLUMN_USAGE
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('tenants', 'roles', 'users', 'sessions',
                     'recovery_requests', 'incidents', 'risk_assessments',
                     'security_events')
ORDER BY TABLE_NAME, CONSTRAINT_NAME, ORDINAL_POSITION;
```

These queries do not select account rows, password hashes, or session token hashes. Compare the output to the entity annotations and the migration file. The local schema was not available for inspection in this review.

## Risk assessment changes

The current entity adds nullable or defaulted assessment detail columns for rule score, profile deviation score, risk category, evidence quality, model version, explanation, and recommended action. Existing assessment rows are retained; application startup may add the corresponding columns through Hibernate schema update. No destructive migration is defined or run by this project.

Assessment reads use tenant and user filters, backed by indexes on `(tenant_id, user_id, created_at)` and `(tenant_id, created_at)`. Admin roles can inspect tenant assessment history and same-tenant behavioral profile summaries. Ordinary users can read only their own assessments. Explanations do not include raw bearer tokens, password data, or full device/network values.

## Isolation and retention notes

The application derives the tenant from the authenticated session and uses tenant-scoped repository methods for cross-user resources. Global email uniqueness is enforced by the current user entity. Session and security-event rows store IP and device identifiers for security operations; retention and IP anonymization policies have not been implemented.

The sample database credentials in `database/init.sql` and Hibernate `ddl-auto=update` are for local development. Use the versioned production migration process and a least-privilege database account before deployment.
