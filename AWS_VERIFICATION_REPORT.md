# AWS and Application Verification Report

## Verified in this local review

- Git checkout is `main` at `2e4ab70`; the starting working tree was clean and matched `origin/main` by status.
- The backend Vercel configuration previously set only `framework: container` and omitted a service entrypoint. A local configuration change now names `Dockerfile.vercel` and routes backend requests to that service. It has not been deployed or verified on Vercel.
- The production profile used the local recovery-code provider while hiding the code in the response. That could move an account into recovery without delivering a code. Production now selects an unavailable provider until real delivery is configured; request handling returns the generic response without changing account state when delivery fails.
- Security-event application log messages no longer include tenant IDs, user IDs or IP addresses. The database event retains its existing audit fields.
- Java 24.0.2, Maven 3.9.16, Node 24.13.0, npm 11.6.2, and Docker CLI 29.5.3 are available. Only JDK 24 was found in `C:\Program Files\Java`; a Java 17 runtime is not installed there. Terraform, Checkov, and AWS CLI are unavailable. The Docker daemon is not running/available. Terraform formatting/validation, Checkov, Docker image build, and Java 17 runtime execution remain unverified.
- Read-only AWS Core inventory on 19 December 2026 verified one running `t3.micro` EC2 instance with status checks `ok`, disabled basic monitoring, one attached encrypted 8 GiB volume, no instance profile, and no SSM managed node. In `us-east-1`, zero trails, CloudWatch alarms/log groups, SNS topics, S3 buckets, snapshots, AWS Backup plans, SSM parameters, Secrets Manager secrets, CloudFront distributions, Route 53 zones, ACM certificates, API Gateway APIs, and WAF web ACLs were found. GuardDuty returned `SubscriptionRequiredException`; its status is unverified. No AWS write API was called.

## Test status

`mvn -B test` passed **119 tests, 0 failures, 0 errors, 0 skipped; BUILD SUCCESS** on Java 24.0.2; compilation used `--release 17`. Two new path-sanitization tests passed. The first test launch stalled at Mockito self-attachment, then passed when run with the locally cached Mockito 5.17.0 jar as Surefire's Java agent. `node --check` passed for 16 frontend JavaScript files. Backend/frontend Vercel JSON files and GitHub Actions YAML parsed successfully. `mvn -B -DskipTests package` passed and created `backend/target/ato-containment-backend-0.1.0-SNAPSHOT.jar` (63,548,571 bytes; SHA-256 `ED472AE85D57F35C4166032410538C3FA7C46C816FA19AD06A964D7B7148D723`).

Do not infer cloud behavior from a local test. Vercel redeployment, EC2/SSM, TiDB restore, CloudWatch/SNS, CloudTrail/EventBridge, S3 backup/restore, HTTPS, and browser workflows require owner-side checks.

## Outstanding risks

- No durable login/recovery rate limiter; safe client identity must be established at the actual proxy before implementing one.
- Session/password-change logs now omit identifiers and network/device details. Request and error-response paths mask UUID segments; runtime redaction remains to be checked in deployed logs.
- No real email/SMS recovery delivery. The production path now avoids locking accounts when delivery is unavailable.
- Medium-risk step-up verification is not implemented.
- ML is still a locally trained one-class detector in shadow mode. Synthetic scenario counts are not real-world accuracy evidence.
- Existing production AWS and database state is not changed or independently rechecked in this task.
