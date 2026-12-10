# API Reference

The backend serves JSON under `/api`; timestamps use ISO-8601. Protected endpoints require `Authorization: Bearer <sessionToken>`. The tenant is resolved from the database-backed session, never from a request parameter or body. Controllers use `CurrentSessionResolver`; there is no general Spring Security filter chain.

## Routes

| Method | Path | Access | Behavior |
|---|---|---|---|
| GET | `/api/health` | Public | Application and database health |
| POST | `/api/auth/register` | Public | Create a tenant and its first tenant admin, then start a session |
| POST | `/api/auth/login` | Public | Verify credentials, assess risk, and create a session when allowed |
| POST | `/api/auth/logout` | Optional bearer token | Revoke the supplied valid current session |
| POST | `/api/auth/logout-all` | Bearer token | Revoke all sessions for the caller |
| GET | `/api/auth/me` | Bearer token | Return the current user |
| PUT | `/api/auth/password` | Bearer token | Change password and revoke other sessions |
| GET | `/api/tenants/me` | Bearer token | Return the caller's tenant |
| GET | `/api/users` | Bearer token | List users in the caller's tenant |
| GET | `/api/users/{id}` | Bearer token | Read a same-tenant user; another tenant's ID returns 404 |
| GET | `/api/users/{id}/sessions` | Tenant/security admin | List active, unexpired sessions for a same-tenant user; tokens are never returned |
| POST | `/api/users` | Tenant/security admin | Create a same-tenant user |
| PUT | `/api/users/{id}` | Tenant/security admin | Update a same-tenant user |
| DELETE | `/api/users/{id}` | Tenant/security admin | Delete a same-tenant user |
| POST | `/api/containment/users/{userId}` | Tenant/security admin | Contain an active same-tenant account |
| GET | `/api/sessions` | Bearer token | List the caller's sessions |
| DELETE | `/api/sessions/{id}` | Bearer token | Revoke one of the caller's sessions |
| DELETE | `/api/sessions` | Bearer token | Revoke all of the caller's sessions |
| GET | `/api/risk-assessments` | Bearer token | Admin: tenant history or optional `userId`; user: own history only |
| GET | `/api/risk-assessments/{id}` | Bearer token | Same-tenant assessment; admin or assessment owner |
| GET | `/api/risk-intelligence/model-health` | Tenant/security admin | ML enabled state, model version, configured minimum and advisory threshold |
| GET | `/api/risk-intelligence/users/{userId}/profile` | Tenant/security admin | Same-tenant aggregate behavioral profile; excludes raw device and IP values |
| GET | `/api/security-events` | Bearer token | Tenant event search; filters: `userId`, `eventType`, `severity`, `from`, `to`, `page`, `size` |
| GET | `/api/incidents` | Bearer token | List caller's tenant incidents |
| GET | `/api/incidents/{id}` | Bearer token | Read a same-tenant incident |
| POST | `/api/incidents/{id}/investigate` | Tenant/security admin | Move an open incident to investigation |
| POST | `/api/incidents/{id}/contain` | Tenant/security admin | Mark an incident contained |
| POST | `/api/incidents/{id}/recover` | Tenant/security admin | Mark an incident recovered |
| POST | `/api/incidents/{id}/close` | Tenant/security admin | Close a recovered incident |
| POST | `/api/recovery/request` | Public | Start recovery; generic response unless private test-code option is enabled |
| GET | `/api/recovery/{id}/status` | Public | Read recovery request status |
| POST | `/api/recovery/{id}/verify` | Public | Verify a recovery code |
| POST | `/api/recovery/{id}/complete` | Public | Set a new password after verification and create a session |
| GET | `/api/recovery/admin?userId={id}` | Tenant/security admin | Read same-tenant recovery history |

## Risk response details

Successful login responses and risk-assessment objects include the final score, existing `RiskLevel`, four-way `riskCategory`, deterministic rule score, profile-deviation score, model anomaly score and readiness, evidence-quality label, signals, explanation, model version, decision, and recommended action. The Tribuo one-class SVM score is a coarse anomaly indicator, not an account-takeover probability. The default weighted score uses 70% rules, 20% behavioral deviation, and 10% model output, with configurable normalized weights. Deterministic rules and token replay remain the controls that can block or contain under default shadow settings.

Example assessment response (illustrative values):

```json
{
  "id": "assessment-uuid",
  "userId": "user-uuid",
  "score": 35,
  "behavioralAnomalyScore": 0,
  "behavioralModelReady": false,
  "ruleBasedScore": 50,
  "behavioralDeviationScore": 0,
  "riskCategory": "SUSPICIOUS",
  "evidenceQuality": "LOW",
  "modelVersion": "account-ocsvm-v1",
  "explanation": "Deterministic rule subtotal: 50/100; model history is not yet available.",
  "recommendedAction": "Allow login under the current policy and monitor; step-up verification is not implemented.",
  "riskLevel": "MEDIUM",
  "signals": ["NEW_DEVICE", "PASSWORD_CHANGED"],
  "triggerType": "LOGIN",
  "decision": "CHALLENGE",
  "createdAt": "2026-12-06T12:00:00Z"
}
```

`GET /api/risk-assessments` returns tenant-wide history to admins; ordinary users receive only their own assessments. Detailed profile and health endpoints are administrator-only. The API does not expose raw model internals, per-tenant thresholds to ordinary users, or data from another tenant.

The service does not infer geography from IP. No trusted location, ASN, VPN, or proxy source is configured. Medium-risk responses may include a `CHALLENGE` recommendation, but no step-up verification endpoint or challenge delivery is implemented; login remains allowed. Recovery codes are hashed and expire after 15 minutes, with five incorrect attempts per request. No recovery rate limiter or email/SMS delivery is configured.

## Configuration

| Environment variable | Default | Purpose |
|---|---:|---|
| `APP_RISK_ML_ENABLED` | `true` | Enable local anomaly training/scoring |
| `APP_RISK_ML_MINIMUM_TRAINING_SAMPLES` | `20` | Clean samples required before scoring |
| `APP_RISK_ML_PROFILE_WINDOW` | `100` | Maximum recent clean events read for a profile |
| `APP_RISK_ML_ANOMALY_THRESHOLD` | `75` | Advisory anomaly indicator threshold on the 0–100 display scale |
| `APP_RISK_ML_SHADOW_MODE` | `true` | Keep model evidence from changing the login action |
| `APP_RISK_ML_AUTO_CONTAINMENT_ENABLED` | `false` | Optional ML-assisted containment; still requires strong rule evidence |
| `APP_RISK_WEIGHT_RULE` | `0.70` | Rule component weight |
| `APP_RISK_WEIGHT_BEHAVIOR` | `0.20` | Profile deviation component weight |
| `APP_RISK_WEIGHT_ML` | `0.10` | Model component weight |

Weights are normalized by the backend and must be non-negative, with at least one positive value. Model errors or missing history fall back to deterministic rules. Settings are environment-driven; there is no admin settings API.

## Known limits

Input validation is not consistent across every endpoint. There is no labeled attack dataset, trained supervised model, model calibration, real-world accuracy result, geolocation provider, AWS deployment, or EBS snapshot recovery integration. The Postman collection may not cover all routes; check `tests/postman/` before relying on it.
