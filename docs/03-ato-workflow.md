# Account Takeover Workflow

This describes implemented behavior. The service does not perform production geolocation, step-up challenges, supervised classification, or external AI calls.

## Login assessment

The service checks credentials and account status before assessing a login. A failed or unknown-account attempt does not reach the risk model. For a valid active account, the engine evaluates these deterministic rules:

| Signal | Rule points | Evidence |
|---|---:|---|
| `NEW_DEVICE` | 20 | Device ID not seen in a prior session for this user |
| `MULTIPLE_FAILED_LOGINS` | 20 | Account has at least three accumulated failed logins |
| `PASSWORD_CHANGED` | 30 | Password changed within the last ten minutes |
| `SUSPICIOUS_SESSION` | 25 | At least three active sessions already exist |
| `TOKEN_REPLAY` | 50 | Same session token appears from a different device or IP within ten minutes |

The old client-supplied `X-Simulated-Location` value is not used as trusted geographic evidence. A new IP/network is not by itself an attack signal. No country, region, ASN, VPN, or proxy signal is currently evaluated.

The local model uses up to 100 most recent clean successful login events for the same tenant and user. It requires 20 clean samples by default. The one-class SVM uses UTC hour and weekday patterns and time since the previous clean login. A separate profile-deviation score reports how rarely the current device and network occur in that history, keeping device/network familiarity out of the SVM feature vector. Events with a risk signal or severity other than `INFO` are excluded from training. Training is refreshed from the rolling history when an assessment runs. Model errors or missing history leave authentication on the deterministic rules.

The default normalized score is:

```text
score = round(0.70 × capped_rule_score
            + 0.20 × profile_deviation_score
            + 0.10 × model_anomaly_score)
```

All component values and the final score are limited to 0–100. Configured weights are normalized to sum to one. The one-class SVM emits only an anomaly class mapped to 0 or 100 for display; it is not an account-takeover probability. Category bands are `LEGITIMATE` below 20, `SUSPICIOUS` 20–39, `HIGH_RISK` 40–69, and `LIKELY_ACCOUNT_TAKEOVER` at 70 or higher. Existing `RiskLevel` bands remain LOW below 30, MEDIUM 30–59, and HIGH at 60 or more.

In default shadow mode, ML and profile evidence affect the recorded score and explanations but cannot change the login action. Existing deterministic HIGH-risk rules block and contain. Optional ML-assisted containment is off by default; when explicitly enabled it still requires at least 40 deterministic rule points plus an anomalous model result. Token replay always follows its existing deterministic revoke-and-contain path. The MEDIUM response may flag a challenge recommendation, but no verification challenge is enforced; login is allowed under the current policy.

## Session replay

Authenticated requests resolve the bearer token to an active, unexpired session. Replay detection runs before the session activity timestamp and device/IP are updated. A qualifying mismatch within ten minutes revokes that session, records a critical event and assessment, contains the account, revokes other active sessions, and opens or updates an incident.

## Incidents and containment

High-risk deterministic login and token replay can trigger automatic containment. A tenant or security admin can also contain an active account in their tenant through `POST /api/containment/users/{userId}`. Containment marks the account `CONTAINED`, revokes sessions, records security events, and opens or updates an incident.

Incident transitions supported by the service are `OPEN → INVESTIGATING`, `OPEN → CONTAINED`, `INVESTIGATING → CONTAINED`, `CONTAINED → RECOVERED`, and `RECOVERED → CLOSED`. The incident `contain` operation changes incident status only. Manual account release is not implemented.

## Recovery

The self-service flow uses a six-digit code tied to a recovery request ID. It stores a SHA-256 hash, expires after 15 minutes, and fails after five incorrect attempts. Verification is idempotent after success; a completed request cannot be reused. Completion requires a verified, unexpired request and a password of at least eight characters. It activates the account, clears its failed-login count, revokes existing sessions, updates contained incidents, records the event, and creates a new session.

There is no email or SMS provider or rate limiter. A valid request sets the account to `RECOVERY_IN_PROGRESS`. By default, the response does not expose the request ID or code. `APP_RECOVERY_EXPOSE_TEST_CODE=true` returns them only for a matching, non-disabled account and is for private local testing only; it reveals account existence.

## Assessment API access

Assessment history is available to admins within their tenant and to ordinary users for their own account only. Detailed risk profiles and model health require an administrator role. See the [API reference](05-api-design.md).
