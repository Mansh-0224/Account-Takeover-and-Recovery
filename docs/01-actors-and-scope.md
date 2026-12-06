# Actors and Scope

## Purpose

This project demonstrates account takeover detection, containment, and recovery for a small multi-tenant SaaS application. It provides a demo account system so the security workflows can be exercised locally.

## Actors

| Actor | Current role and access |
|---|---|
| SaaS user | `USER`; manages their own profile and sessions and can use public recovery routes. |
| Tenant admin | `TENANT_ADMIN`; manages users and performs the administrative incident and recovery-history actions allowed within their tenant. |
| Security admin | `SECURITY_ADMIN`; receives the same tenant-scoped access as other signed-in users; cross-tenant administration is not implemented. |
| System | Evaluates login risk, records security events, contains accounts on high-risk login or token replay, and applies recovery state changes. |
| Simulated attacker | A test scenario only; there is no attacker account role or production attack simulator. |

## Implemented behavior

- Tenant-scoped registration, login, opaque bearer-token sessions, session management, and role checks.
- Explainable login rules combined with a tenant-scoped local one-class SVM over clean login history.
- Security-event search, incident lifecycle actions, automatic containment, and self-service recovery.
- Device and network familiarity plus time-pattern signals; raw IP addresses are not treated as geographic locations.

Medium-risk login is flagged for step-up verification, but no challenge is enforced. The recovery code is not delivered by email or SMS. A local test option can expose a code for private development. See the [workflow](03-ato-workflow.md) and [API reference](05-api-design.md) for the current details.

## Not implemented

- Email/SMS recovery delivery, step-up challenge, refresh-token rotation, manual account release, and admin-approved recovery.
- Cross-tenant security-admin operations, ML training from labeled data, external AI services, and AWS hosting or EBS snapshot recovery.
- Production deployment controls, database migrations, and broad production hardening.
