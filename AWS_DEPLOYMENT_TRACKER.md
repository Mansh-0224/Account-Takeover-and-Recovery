# AWS Deployment Tracker

## Current update — 19 December 2026

- Read-only AWS Core calls confirmed the EC2 host is running and its instance/system status checks are `ok`. It has an encrypted 8 GiB volume, no instance profile, and no SSM managed-node registration. No current AWS integration resources from the inventory were present in `us-east-1`; GuardDuty could not be queried due to `SubscriptionRequiredException`.
- The repository now contains optional Terraform definitions for SSM role preparation, CloudWatch/SNS alerts, CloudTrail/EventBridge management events, and private S3 storage for approved exports. Feature switches default to `false`; nothing was applied.
- Vercel backend container entrypoint configuration was corrected locally. No Vercel deploy or live service change was made.
- Full Maven suite passed 119 tests under Java 24; a fresh package JAR was built. Java 17 runtime, Terraform/Checkov, and Docker image validation remain unverified in this workstation.
- Session lifecycle and password-change logs omit identifiers and device/network details. UUID path segments are masked in request logs and API error paths; runtime log redaction remains to be checked after deployment.
- No AWS resources, live database, deployment files, or DNS settings were changed.

---

Last updated: 13 December 2026

## Current work

Read-only review of the existing AWS deployment environment. No AWS API call or resource change has been performed by this review. The AWS CLI and Session Manager plugin are not available on the local command path; console and host observations below were supplied by the project owner and have not been independently queried.

## Resources inspected so far

- EC2: one running Amazon Linux 2023 `t3.micro`; IMDSv2 is required; no IAM role is attached; EC2 monitoring is disabled. Public and private addresses were intentionally omitted.
- Inbound network rules: SSH from one `/32` source; HTTP and HTTPS from the internet; no public database or backend port rule was shown.
- Outbound network rule: all traffic is allowed.
- Root EBS volume: 8 GiB `gp3`, encrypted with the AWS-managed EBS key; status checks and initialization were reported okay.
- VPC inventory: the owner reports one existing VPC, six subnets across `us-east-1a` through `us-east-1f`, one route table, and one internet gateway.
- Route table: the owner reports an active `0.0.0.0/0` route to the internet gateway and an active local route for the VPC CIDR. The owner confirms that the instance subnet has automatic public IPv4 assignment enabled.
- CloudTrail Event history: the owner confirmed that the `us-east-1` console page loaded and showed recent management events on 12 December 2026. This verifies Event history visibility only; it does not verify an ongoing trail or CloudWatch integration. The owner-provided event list showed root-account console activity; routine administration should use a least-privilege IAM identity.
- Region and selected reuse targets were supplied in the deployment request; the EC2 and EBS details were provided through the console output.

## Application deployment status

The owner initially supplied host output showing `ato-containment` active, MariaDB active, and both ports 3306 and 8080 listening on all interfaces. The matched journal excerpt contained HTTP 404 requests to `/api/experimental/...`; it did not show a database startup failure. On 12 December the owner reported HTTP 200 and `status: UP` for direct Spring Boot health, local Nginx proxy health, and the external public API route. Nginx is active and its config test passed; its existing server block uses `/usr/share/nginx/html`, which the owner confirmed served the stock welcome page. The ATO frontend is hosted on Vercel instead. On 13 December, after adding `SERVER_ADDRESS=127.0.0.1` to the service environment and restarting the backend, the owner supplied `ss` output showing Java listening on `127.0.0.1:8080`; local and public HTTPS health checks both returned service and database UP. The owner also reported changing MariaDB's bind address to `127.0.0.1` and passing its local connection and application health checks; the resulting MariaDB listener output was not supplied. An external port test from the owner's Windows machine returned 80/443 reachable and 3306/8080 unreachable. No AWS control-plane resources were changed.

The owner has chosen Vercel for frontend hosting. The static site is deployed at the supplied Vercel URL; it uses `frontend/` as the root directory, the `Other` preset, and no build step. Python 3.11 and Certbot 5.11.0 are installed on EC2. An IP-address certificate was issued. On 13 December, `certbot renew --quiet` ran successfully under the twice-daily systemd timer at 00:00 and 12:00 UTC; Certbot emitted DSA deprecation warnings but exited successfully. Nginx configuration validation passed, HTTP returned 308 to HTTPS, and HTTPS health returned service and database UP. A local `frontend/vercel.json` rewrite routes `/api/*` to the EC2 API over HTTPS; the Vercel production API health route returned HTTP 200 and service/database UP. After a 403 on registration, an OPTIONS preflight returned `Invalid CORS request`; the owner added the exact Vercel production origin to `APP_CORS_ALLOWED_ORIGINS`, restarted the service, and the next preflight returned HTTP 200 with the expected allow-origin, methods, and headers. The owner reports the Vercel automation bypass secret was revoked and public health still worked. The owner also reports completing browser login and session checks. Detailed browser outputs were not supplied. The EC2 Nginx root remains the default welcome page; Vercel is the selected frontend host. A frontend copy remains staged on EC2 but is not live.

## Remaining checks

- Inspect configured database backup jobs and snapshot retention, then perform a safe isolated restore test before considering backup/recovery verified.
- EC2 host checks found no matching systemd backup timer or root crontab, no `/var/backups` directory, and no SQL backup artifacts in the searched paths. Root volume has 5.5 GiB available. EBS snapshot inventory/retention and restore remain unverified.
- Confirm the resulting MariaDB listener is restricted to `127.0.0.1`; the owner reports success but did not provide its final `ss` output.
- Complete browser verification of registration, account-specific login history, and session revocation. The owner reports login/session checks passed; registration CORS preflight now passes, but a successful registration response was not explicitly supplied.
- Review token storage, rate limiting, recovery delivery, ML evaluation, CloudTrail trail logging, CloudWatch monitoring/alerts, database backup restoration, and resource/cost monitoring.
- AWS console and host findings remain owner-reported; this review has not queried AWS APIs directly.

## Cost and changes

- The stated existing architecture baseline is approximately $12/month, but it has not been independently priced or checked against the current bill.
- No AWS control-plane resource was created or changed by this review. The owner installed Python 3.11/Certbot, configured a renewal timer and Nginx HTTPS listener, and staged frontend files on the existing EC2 host. No backend JAR was uploaded during this review. No instance, volume, security group, database data, DNS, or billing setting was changed by this review.

## Next steps

1. Inspect the existing EBS snapshot's status/date and any snapshot policy; host checks found no scheduled database backup or local dump. Do not call backups verified until a safe isolated restore succeeds.
2. Confirm MariaDB's final listener and repeat Vercel API health and browser registration/history/session checks.
3. Inspect the existing CloudTrail trail, CloudWatch monitoring/alerts, and cost controls. Do not create paid resources or alter AWS control-plane resources without approval.
4. Address application blockers: login/recovery rate limiting, real recovery delivery, browser token storage review, and labelled-data ML evaluation. Keep ML in shadow mode until adequately validated.
