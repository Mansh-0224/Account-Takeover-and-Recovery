# AWS Deployment Tracker

Last updated: 12 December 2026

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

Fresh host output supplied on 12 December 2026 shows `ato-containment` active since 28 November, zero restarts, exit status 0; MariaDB is active and both ports 3306 and 8080 are listening. This contradicts the handover's reported restart loop, so the JDBC startup failure is not currently reproduced. The supplied socket listing shows MariaDB bound to all interfaces and Java bound to all IPv4 interfaces; the security group reportedly blocks public access to those ports, but host/service binding should be reviewed for least exposure. The matched journal excerpt contains HTTP 404 requests to `/api/experimental/...`; it does not show a database startup failure. On 12 December the owner reported HTTP 200 and `status: UP` for direct Spring Boot health, local Nginx proxy health, and the external public API route. Nginx is active, its config test passes, the existing server block uses `/usr/share/nginx/html`, and the owner confirmed this serves the stock “Welcome to nginx!” page with the default files. The ATO frontend is not yet hosted there. No server configuration or database was changed in this review.

The owner has chosen Vercel for frontend hosting. The source frontend is plain HTML/CSS/JavaScript under `frontend/`; Vercel project settings should use this as the root directory with the `Other` preset and no build step. The project is not yet connected or deployed on Vercel. The API currently responds publicly over HTTP; configure HTTPS for the API before using login or recovery through a Vercel HTTPS page, because browsers block secure pages from calling insecure HTTP APIs. A frontend copy has also been staged under the EC2 user's home but is not live and is no longer the selected frontend-hosting path.

## Not inspected yet

- Vercel project import and static preview; secure backend HTTPS/API routing and allowed-origin configuration; MariaDB bind-address configuration and whether any private VPC client needs remote database access.
- Live Nginx configuration and running state; public API result at the current endpoint.
- Existing CloudTrail trail and its logging state; CloudWatch logs/metrics/alarms; budgets; Systems Manager; S3 backup setup; Amazon Location resources.
- The AWS resource facts listed above remain owner-reported, not independently queried through an AWS API.

## Cost and changes

- The stated existing architecture baseline is approximately $12/month, but it has not been independently priced or checked against the current bill.
- No AWS resource has been created, modified, stopped, restarted, or deleted. No deployment artifact has been uploaded.

## Next inspection

In the CloudTrail console in `us-east-1`, inspect **Trails** and report only whether a trail exists and whether it is logging. Then, on the EC2 host, collect fresh systemd/MariaDB diagnostics and the relevant redacted journal cause before changing configuration or restarting anything.
