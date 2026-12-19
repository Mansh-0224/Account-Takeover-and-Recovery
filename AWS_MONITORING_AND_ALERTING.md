# Monitoring and Alerts

## Prepared configuration

Optional Terraform provisions a 14-day CloudWatch Logs group, EC2 CPU and status-check alarms, a metric filter for `ACCOUNT_CONTAINED`, an SNS topic, and a subscription only when an administrator email is supplied. It also defines an EventBridge rule for selected IAM, security-group and EC2 management API events. Terraform defaults all integration switches to `false`.

The EC2 log-forwarding agent and its configuration are not installed by Terraform. No CloudWatch resource or SNS message has been verified during this task. The backend's detailed audit event remains in its database; the application log line includes event type and severity only.

## Operational checks after an approved apply

1. Install/configure the CloudWatch agent using the exact log file path and the EC2 instance profile.
2. Confirm a harmless application startup log reaches the expected log group and no sensitive headers or recovery codes appear.
3. Confirm CPU and status-check alarms evaluate the existing instance ID.
4. Confirm the SNS subscription email and test delivery with a generic message.
5. Trigger a containment event only in a disposable test tenant, then confirm one metric increment and generic notification.
6. Make no changes to security groups or IAM permissions as part of an alert test.

CloudWatch and SNS costs depend on log volume, metric/alarm usage, and notification delivery. Keep log retention short and review the account bill before enabling these resources.
