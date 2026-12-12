# Architecture and Modules

The application is a single Spring Boot service with a plain HTML/CSS/JavaScript client and a MySQL database. The current implementation is described below; this document does not describe the unimplemented AWS design.

```mermaid
flowchart LR
    Browser[HTML / CSS / JavaScript] -->|REST JSON with opaque bearer token| API[Spring Boot controllers]
    API --> Services[Authentication, risk, session, incident, containment, recovery]
    Services --> Repos[Spring Data JPA repositories]
    Repos --> DB[(MySQL)]
    Risk[Rule scorer + Tribuo one-class SVM] --> Services
```

## Request and tenant handling

`CurrentSessionResolver` hashes and resolves the bearer token to an active database session. It supplies the user, tenant, role, and session identifiers to controllers. Tenant identifiers are taken from this server-resolved session, never trusted from request data. Repositories and resource lookups used by the API apply tenant filters.

Passwords use BCrypt. Session tokens are random opaque values returned once at login; only their SHA-256 hashes are stored. There is no JWT authentication, refresh-token rotation, Spring Security filter chain, or separate audit-log table.

## Risk intelligence

`RiskEngine` combines existing deterministic login rules with a per-tenant/per-user profile. `BehavioralAnomalyModel` builds a rolling window of up to 100 clean successful login events and trains a Tribuo 4.3.2 one-class SVM locally. Its numeric features represent UTC hour and weekday cycles and the interval since the preceding clean login. A separate profile-deviation component measures device and network frequency. It trains only on `LOGIN_SUCCESS` events with `INFO` severity and the exact no-risk success description; failed, suspicious, blocked, and unverified events do not enter the trusted profile.

The weighted score defaults to 70% deterministic rule score, 20% profile deviation, and 10% model anomaly score. Weights are configurable and normalized to sum to one. The rule component is capped at 100 and the final score is clamped to 0–100. The SVM output is mapped to a coarse 0/100 anomaly indicator; it is not a calibrated probability. The default minimum is 20 clean samples, the profile window is 100, shadow mode is enabled, and ML-only containment is disabled. Existing replay handling remains deterministic. The model is retrained from the rolling history at assessment time; it does not persist a trained model artifact.

The system does not use raw IPs as geographic locations. The current project has no configured trusted geolocation source or reliable stored country history. No ASN, VPN, or proxy intelligence is available. Supervised classification is not enabled because no trustworthy labelled account-takeover dataset is present.

## Data and schema changes

Risk assessment records retain the existing tenant and user IDs, score, risk level, signals, trigger, and decision. Additive fields record rule score, behavioral deviation, category, evidence quality, model version, explanation, and recommendation. The default development profile keeps Hibernate `ddl-auto=update` with Flyway disabled. The production profile runs versioned Flyway migrations and then Hibernate `ddl-auto=validate`. Do not point the development configuration at a production database.

## AWS status

AWS deployment, automated EBS snapshot recovery, and AWS infrastructure are not implemented. `terraform/` does not define deployable resources.
