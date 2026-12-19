# AWS Security Integration

## Current state

The application has no AWS SDK client or live AWS integration. Production secrets are supplied as environment variables. Spring Boot uses BCrypt, opaque bearer tokens, tenant-scoped authorization, server-side session revocation, and security-event records. ML remains advisory; its output must not be treated as a takeover probability.

## Prepared controls

- **EC2 role:** optional Terraform creates an EC2 trust role and instance profile with `AmazonSSMManagedInstanceCore`. It does not attach the profile to the existing instance. No application secret read permission is granted until the exact secret path and retrieval mechanism are selected.
- **Parameter Store:** standard `SecureString` is the lower-cost option for a small set of configuration values. Use the EC2 role and AWS-managed KMS key; never add access keys to application configuration. Vercel deployments continue to require environment variables in Vercel settings.
- **Session Manager:** use SSM only after the managed node appears online and a shell connection succeeds. Keep the existing restricted SSH path until that test is complete.
- **CloudWatch and SNS:** optional Terraform configures a 14-day application log group, CPU and EC2 status alarms, a containment metric alarm, and an SNS topic. Email delivery is pending subscription confirmation. The CloudWatch agent is not installed or configured by this repository.
- **CloudTrail and EventBridge:** optional Terraform configures one multi-region management-event trail and selected IAM, security-group, and EC2 API event notifications. It does not enable data events. Confirm there is no existing trail before enabling this option.
- **S3:** optional private bucket for explicitly approved exports. No production TiDB export is performed, and no S3 bucket is created by these changes.

## Application security gaps

The production recovery provider now fails closed: it does not create a request or lock an account when delivery is unavailable. Real email/SMS delivery is still missing, so public self-service recovery is not operational. Login and recovery request throttling are also missing; use a durable limiter after choosing a trusted client identity at the selected ingress. Do not trust arbitrary `X-Forwarded-For` values. Medium-risk assessments return a challenge recommendation, but a step-up challenge flow is not implemented.

Application security-event logs omit tenant/user IDs and IP addresses; the database audit record remains the detailed source. Session lifecycle and password-change logs omit identifiers, device identifiers, and IP addresses. Request logs mask UUID path segments and omit headers, query strings, and bodies. Runtime redaction still needs verification in deployed environments.

## Safe usage

Terraform options default off. Review `terraform plan` and cost before setting any `enable_*` variable to `true`. Do not apply against production without a separate approval, current AWS inventory, backup, rollback plan, and confirmation of which host/database is authoritative.
