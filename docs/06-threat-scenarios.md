# Threat Scenarios and Test Scope

The scenarios below describe checks for the local application. They are functional security cases, not evidence of real-world model accuracy. Automated backend tests cover authentication, risk rules, replay handling, tenant-scoped reads, incidents, containment, and recovery. Manual browser and live database checks must be reported separately from unit tests.

## Login assessment

- **Known device and network at the usual time:** should produce no familiarity deviation and remain low risk when no other signal is present.
- **New device on a familiar network:** produces a device familiarity signal; a single unfamiliar device must not automatically block or contain the account.
- **New device and unfamiliar network at an unusual time:** produces combined profile/model evidence. Under default shadow mode, this evidence changes the recorded score and explanation but not the login action.
- **Frequent network changes with a known device:** IP novelty alone is not a deterministic attack signal. The weighted profile score should remain contextual and must not automatically contain the account.
- **Several authentication failures followed by a valid login:** the deterministic failed-login rule contributes to risk; failures and suspicious assessments are excluded from trusted model training.
- **Login after recovery:** recovery revokes prior sessions and creates a new session. The model has no special recovery-trained label; normal deterministic checks continue.
- **Insufficient history or model failure:** the model is unavailable and login uses deterministic rules only.

## Session replay and tenant isolation

- Reuse a session from a different device or IP within the configured ten-minute window. The resolver should reject the request, revoke the session, record replay, contain the account, and open or update an incident.
- Attempt to read a user, incident, assessment, or behavioral profile outside the caller's tenant. The endpoint should return not found and must not reveal the other tenant's details.
- Ordinary users may request only their own risk assessment history. Model health and profile summaries require a tenant/security admin.

## Recovery abuse

- Submit an incorrect code five times for a request. The request should fail and the event should be recorded.
- Reuse a completed recovery request. Completion should be rejected.
- Verify that the default response does not expose a code or request identifier. The local test-code option reveals account existence and must not be enabled on a public host.

## Evaluation limits

There is no trustworthy labelled login dataset in the repository. Synthetic cases may confirm code paths and expected behavior, but synthetic precision, recall, F1, false-positive rates, ROC-AUC, or PR-AUC must not be presented as real-world accuracy. The one-class SVM score is not calibrated as the probability of an account takeover. Supervised training and performance claims remain disabled until trusted labels and independent validation are available.
