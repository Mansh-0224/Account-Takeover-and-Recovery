# Hosting and AWS Architecture

## Current deployment

The owner reports that the static frontend and Spring Boot backend are deployed separately on Vercel and use TiDB Cloud over TLS. The owner has verified the backend health endpoint through both Vercel domains. The earlier EC2 deployment remains separate and must not be treated as the active application or database without a fresh host check. No AWS changes are made by this repository.

```mermaid
flowchart LR
  Browser --> Frontend[Vercel static frontend]
  Frontend -->|/api rewrite| Backend[Vercel Java container]
  Backend -->|TLS| DB[TiDB Cloud]
```

## Prepared AWS target

The repository prepares optional AWS infrastructure for the existing EC2 host; all Terraform feature switches default to `false`. An operator must review the plan and cost before enabling a switch or applying anything.

```mermaid
flowchart LR
  Browser --> Nginx[Nginx on existing EC2]
  Nginx --> Spring[Spring Boot service]
  Spring -->|TLS| TiDB[TiDB Cloud]
  EC2 --> SSM[Systems Manager]
  EC2 --> CW[CloudWatch Logs and alarms]
  CW --> SNS[SNS administrator alerts]
  Events[CloudTrail management events] --> EB[EventBridge rules] --> SNS
  Export[Approved database export] --> S3[Private encrypted S3 bucket]
```

The AWS deployment is **prepared, not applied or verified**. Terraform does not recreate the EC2 instance, attach a role to it, migrate data, create domain records, install a certificate, or deploy the frontend. Production remains on the current reported Vercel/TiDB path until an operator deliberately migrates and verifies it.

## Decisions

- Keep the existing BCrypt, opaque bearer-token, tenant, session, incident and recovery model. Cognito is not a drop-in replacement for these application controls.
- Use standard-tier Systems Manager Parameter Store only if EC2 is selected. The current application reads environment variables; no AWS SDK secret retrieval is implemented.
- Route generic containment and infrastructure notices through CloudWatch alarms and SNS. Do not send user identifiers, IP addresses, tokens, recovery codes or passwords in notifications.
- Use one management-event CloudTrail trail only after confirming there is not already a trail. Do not enable data events by default.
- Use the optional S3 bucket only for approved exports, with public access blocked, AES-256 encryption, versioning, and a configurable expiration rule. TiDB's managed backups are separate from EBS snapshots.
- Keep the existing Nginx proxy and Let's Encrypt certificate path if EC2 remains the host. ACM public certificates are intended for supported integrated services, not direct installation as a normal Nginx certificate file.

## Security and operations not yet verified

The recent source changes do not demonstrate that AWS resources exist, that SSM can connect, that application logs reach CloudWatch, that an SNS subscription is confirmed, or that a backup can be restored. See [AWS_MANUAL_ACTIONS.md](AWS_MANUAL_ACTIONS.md) for the ordered operator checks.
