# Operations, Security Gaps, and ML Evaluation

This document describes the current Vercel and TiDB Cloud deployment and the checks needed before relying on it for real users. It does not certify production readiness.

## Current deployment and security gaps

The frontend is hosted on Vercel, and the Spring Boot API is deployed as a Vercel container. The API connects to a TiDB Cloud Starter MySQL-compatible database. The owner has verified that the frontend API proxy and backend health endpoints report the service and database as up, and has reported fresh-account registration testing complete.

Source review found these remaining application risks:

- **Login throttling:** failed attempts are recorded and increment an account counter, but there is no effective request throttle or temporary lockout. Add enforcement at a trusted shared boundary or use a durable, atomic store. A per-process counter is not sufficient for serverless instances.
- **Recovery request throttling and delivery:** verification codes are hashed, expire, and allow at most five attempts per request. Repeated requests can create a new request, and there is no configured email or SMS delivery provider. Production must not expose test codes; configure delivery and rate limits before advertising self-service recovery.
- **Step-up authentication:** medium-risk login assessments can be allowed through; no real second-factor challenge is implemented.
- **Model enforcement:** the one-class SVM is advisory and shadow-mode by default. It must remain so until evaluation on representative, trustworthy labeled events supports a policy change.
- **Proxy-derived client IP:** controllers currently read `HttpServletRequest.getRemoteAddr()`. Verify what address the Vercel runtime supplies before using IP-based security policies; do not trust an arbitrary forwarded header without a trusted-proxy configuration.

Account lockout and rate-limiting changes should preserve generic authentication errors, avoid locking a tenant out through one shared NAT, and work across concurrent serverless instances. Validate those requirements before changing the policy or database schema.

## Database backups and restore checks

The deployed database is TiDB Cloud Starter, not the former EC2 MariaDB instance. The owner reports the Backup page now lists a successful snapshot started at 2026-12-17 07:01 UTC and expiring at 2026-12-18 07:01 UTC, confirming daily backup creation and one-day retention for this cluster. **Restore has not been tested**, so recovery capability is not yet verified. Before relying on backups, confirm a restore can be made into a separate test instance without enabling paid usage. The free-plan backup cannot be managed through the Starter backup API. Do not enable a spending limit just to personalize the schedule without reviewing its billing effect.

Safe restore rehearsal:

1. In the TiDB console, inspect the cluster's backup page and record the latest completed backup time and expiry.
2. Restore that backup to a **new, separate** test cluster. Do not restore over the active cluster.
3. Connect the application or a read-only SQL client to the restored cluster using credentials held outside the repository.
4. Compare table names and row counts for tenants, users, roles, sessions, incidents, security events, recovery requests, and risk assessments. Do not print password hashes or token hashes.
5. Run the API health check against the restored cluster and a read-only registration/authentication smoke test only if the test cluster is isolated and disposable.
6. Record elapsed restore time, verified backup timestamp, differences, and cleanup plan. Obtain approval before deleting the temporary cluster.

An automatic backup setting is not proof of a successful restore. No restore rehearsal has been verified in this project.

## Monitoring and alerting

For the current Vercel + TiDB hosting, use each provider's own project/cluster usage and runtime dashboards. Track API health, error rates, deployment failures, database availability, storage/connection quotas, and provider plan limits. The health endpoint is `GET /api/health` and checks the application and database. Vercel Hobby runtime log retention is limited; preserve a small number of sanitized operational events if longer history is needed. Never export authorization headers, passwords, recovery codes, or raw bearer tokens.

CloudWatch does not automatically monitor Vercel or TiDB. It becomes relevant only for AWS-hosted resources. For a later EC2 deployment, begin with built-in EC2 basic monitoring and a small number of standard CloudWatch alarms; confirm account-specific free allowances and region pricing before enabling custom metrics, detailed monitoring, log ingestion, dashboards, or alarms. Configure budget notifications separately and check that they do not create paid resources.

Suggested operational signals:

- API availability and health response status.
- Backend 5xx rate and restart/deployment failures.
- Database connection failures, storage, and quota headroom.
- Recovery and login failure volume without personal data in metric dimensions.
- Backup completion and restore-test results.
- TLS expiry only if an endpoint is operated directly outside Vercel.

## Synthetic ML scenario evaluation

`backend/src/test/java/com/ato/containment/risk/BehavioralAnomalySyntheticEvaluationTest.java` runs the current temporal one-class SVM against one generated weekly-login profile and prints a confusion matrix plus precision, recall, F1, and false-positive rate for one labeled routine login and one labeled time-shifted login. This is only a reproducible smoke probe: the two synthetic labels are assumptions, not verified attack labels, and do not provide statistically meaningful metrics. Results must not be described as production accuracy, calibrated probability, or evidence of real-world effectiveness.

In the latest local run, the routine weekly login was flagged as anomalous: TP=1, FP=1, TN=0, FN=0 (precision 0.500, recall 1.000, F1 0.667, false-positive rate 1.000 over two cases). The sample is too small for an effectiveness claim, but it reproduces the known false-positive concern and confirms the current model should not enforce account actions.

The risk engine now preserves the ML anomaly result and explanation in shadow mode but excludes that score from the final enforcement score. Deterministic rules and the separate behavioral-deviation component continue to operate. A regression test verifies that a synthetic ML-only anomaly cannot raise the score or change the allow decision while shadow mode is active.

The model currently learns UTC login hour, weekday, and intervals between trusted successful logins. Device and network familiarity are separate frequency-deviation signals in the hybrid scorer; they are not features passed into the SVM. The test does not evaluate cross-tenant security, real device switching, geolocation, or a production workload. Keep ML in shadow mode and deterministic controls in charge.

For a meaningful evaluation, gather a properly governed and anonymized labeled dataset with documented label provenance, define a time-based train/test split by account, report class balance and the confusion matrix, measure inference latency, and review false positives with an operator. Do not train the deployed profile using suspicious or unverified events.

## AWS services to consider later

The app currently runs outside AWS, so adding AWS services now would not automatically secure or monitor the Vercel/TiDB deployment. If the application is deliberately moved back to AWS, inspect the current AWS account, budget alerts, region, and existing resources first. Then evaluate only what the architecture needs:

- CloudWatch basic metrics and a minimal set of standard alarms for EC2.
- A one-copy CloudTrail management-event trail to an access-restricted S3 bucket, with lifecycle/retention chosen deliberately.
- EBS snapshots or database-native backups only after defining retention and completing a restore drill; snapshot storage and excess CloudWatch usage can cost money.
- IAM roles and least-privilege policies; do not put AWS keys in application files or environment committed to Git.
- Systems Manager access as an SSH alternative only after validating permissions and network setup.

Do not enable services or create AWS resources until the expected monthly charge is checked in the AWS Pricing Calculator and approved. Free-tier allowances depend on account eligibility, service, region, and use; “free tier” is not a blanket guarantee of zero cost.

References: [TiDB Cloud Starter backup and restore](https://docs.pingcap.com/tidbcloud/backup-and-restore-serverless/), [Amazon CloudWatch pricing and included allowances](https://aws.amazon.com/cloudwatch/pricing/), [Amazon EBS pricing](https://aws.amazon.com/ebs/pricing/).
