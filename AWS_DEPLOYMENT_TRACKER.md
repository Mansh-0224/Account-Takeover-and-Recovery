# AWS Deployment Tracker

Last updated: 12 December 2026

## Current work

Read-only inventory of the existing AWS deployment environment. No AWS API call or resource change has been performed by this review. The AWS CLI and Session Manager plugin are not available on the local command path; the observations below were supplied by the project owner from the AWS Console and have not been independently queried.

## Resources inspected so far

- EC2: one running Amazon Linux 2023 `t3.micro`; IMDSv2 is required; no IAM role is attached; EC2 monitoring is disabled. Public and private addresses were intentionally omitted.
- Inbound network rules: SSH from one `/32` source; HTTP and HTTPS from the internet; no public database or backend port rule was shown.
- Outbound network rule: all traffic is allowed.
- Root EBS volume: 8 GiB `gp3`, encrypted with the AWS-managed EBS key; status checks and initialization were reported okay.
- Region and selected reuse targets were supplied in the deployment request; the EC2 and EBS details were provided through the console output.

## Not inspected yet

- VPC and subnet route table, internet gateway, and subnet public-address behavior.
- MySQL/MariaDB state, schema, grants, and local service configuration.
- Nginx configuration and running state.
- CloudTrail, CloudWatch, budgets, Systems Manager, S3 backup setup, and Amazon Location resources.

## Cost and changes

- The stated existing architecture baseline is approximately $12/month, but it has not been independently priced or checked against the current bill.
- No AWS resource has been created, modified, stopped, restarted, or deleted. No deployment artifact has been uploaded.

## Next inspection

Use the AWS Console to inspect the selected VPC and subnet route table. Record route destinations and targets, whether the subnet assigns public IPv4 addresses by default, and whether an internet gateway route exists. Do not edit routes or subnet settings.
