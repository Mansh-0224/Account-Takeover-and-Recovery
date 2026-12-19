# AWS Manual Actions

This checklist is a handoff for the owner. Do not apply the prepared Terraform or upload artifacts until each prior decision is clear.

1. **Confirm the source of truth.** In Vercel, confirm the Production frontend and backend deployment URLs and that both return the expected application/API. In AWS, inspect the EC2 service and Nginx page. Do not stop the instance or migrate data until its unique data is accounted for.
2. **Confirm the budget.** Review AWS Billing credits, current-month actual and forecast, and TiDB/Vercel plans. The always-on EC2 plus public IPv4 list-price estimate is already above $5/month before storage/traffic.
3. **Reconcile backups.** In TiDB Cloud, verify the restored test database is separate, check health and schema, and record the restore result. Do not use EBS snapshots as a TiDB backup.
4. **Choose AWS additions.** Review the optional Terraform variables, estimated costs, and `terraform plan` output. All integrations default off; no resource is created until those settings are deliberately enabled and applied.
5. **If approved, test SSM first.** Create/attach the prepared instance profile, wait for the node to appear online, connect with Session Manager, and keep restricted SSH until connection is proven.
6. **If approved, enable monitoring.** Install/configure the CloudWatch agent, confirm 14-day log retention, verify alarms, and confirm the SNS email subscription. EventBridge API-call alerts require both the prepared management-event trail and monitoring switches to be enabled.
7. **If approved, enable the trail/backup bucket.** Inspect existing trails and buckets first, then review the plan. Keep CloudTrail management events only and do not upload production data without a separate backup/export approval.
8. **Deploy only after rollback readiness.** Transfer the tested JAR/static files, back up existing Nginx/systemd configuration, validate, then restart/reload. Verify external HTTPS and complete registration, login, recovery-provider, session-revocation and tenant-isolation checks.

Never share passwords, database connection strings, bearer tokens, recovery codes, private keys, or the value of any Vercel/AWS secret.
