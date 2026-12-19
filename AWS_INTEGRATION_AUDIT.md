# AWS Integration Audit and Costed Plan

## Repository follow-up — 19 December 2026

The previous AWS inventory below is a read-only snapshot from 17 December 2026. A new read-only inventory on 19 December confirmed the existing `t3.micro` instance is running with EC2/system status `ok`, basic monitoring disabled, one attached encrypted 8 GiB volume, no instance profile, and no SSM managed node. It also confirmed zero `us-east-1` CloudTrail trails, CloudWatch alarms/log groups, SNS topics, S3 buckets, EBS snapshots, AWS Backup plans, SSM parameters, Secrets Manager secrets, CloudFront distributions, Route 53 zones, ACM certificates, API Gateway APIs, and WAF ACLs. GuardDuty remains unverified because `ListDetectors` returned `SubscriptionRequiredException`.

Repository follow-up adds optional Terraform definitions and a CI workflow, all with AWS resource switches disabled by default. These definitions have not been run through Terraform/Checkov and have not been applied. This follow-up made no AWS writes. See the current [AWS staging readiness report](AWS_STAGING_READINESS_REPORT.md) and [AWS cost review](AWS_COST_REPORT.md).

**Reviewed:** 17 December 2026
**Scope:** Repository review and read-only AWS API inventory. No AWS resource or application setting was changed.

## Audit result

At the time of the 17 December inventory, the repository had no Terraform resources or AWS SDK application client. The 19 December follow-up adds optional Terraform resources, but no AWS SDK integration for application-side storage, monitoring, identity, threat detection, notifications, or geolocation. The backend is a Spring Boot application with environment-based production configuration and Flyway migrations; the frontend uses a Vercel API rewrite.

The latest owner-reported live arrangement is Vercel for the frontend and backend with a MySQL-compatible TiDB Cloud database. This is distinct from the older EC2/MariaDB/Nginx host. The local repository does not prove either provider's current runtime state. Do not migrate data or tear down either arrangement based on this report.

Older owner-provided AWS observations describe a `t3.micro` Amazon Linux 2023 host in `us-east-1`, an 8 GiB encrypted `gp3` root volume, SSH limited to one `/32`, public ports 80/443, and no public 3306/8080 rule. A historical tracker reports no EC2 role, basic monitoring disabled, Nginx serving its stock page, and an IP-address Let's Encrypt certificate. These observations conflict with the current Vercel/TiDB deployment and with the latest pasted prompt. They are historical evidence, not current AWS verification. The latest prompt says an EBS snapshot was restored, while the earlier tracker says restore was unverified; without console evidence, this remains **owner-reported and independently unverified**.

The AWS Core read-only API connection was verified against the account number in the earlier project console output. Read-only inventory calls covered all 17 enabled commercial regions for EC2 instances, EBS volumes, owned EBS snapshots, Lambda functions, and SNS topics; other regional service checks below are scoped to `us-east-1`. AWS CLI is not available locally. The report does not repeat public IPs, account IDs, resource identifiers, or credentials.

## Live AWS read-only findings

Checked 17 enabled regions on 17 December 2026. No AWS resources were created, changed, stopped, or deleted.

- **EC2 and networking:** one `t3.micro` is running in `us-east-1`; EC2 and system status checks are `ok`, with no scheduled events. IMDSv2 is required. No IAM instance profile is attached, and EC2 detailed monitoring is disabled. The instance has a public IPv4 in a public subnet with an active internet-gateway default route. Its attached security group allows public HTTP/HTTPS and restricts SSH; it has no public 3306/8080 ingress. A separate, unattached security group has a world-open SSH rule; it does not affect this instance while unattached, but should not be attached as-is. Keep SSH restricted to a trusted source.
- **EBS:** one attached, encrypted 8 GiB `gp3` volume. Its encryption uses an enabled AWS-managed KMS key. `DescribeSnapshots` returned **zero snapshots owned by this account in all 17 regions**. No EBS Data Lifecycle Manager volume policy or AWS Backup plan/vault was found in `us-east-1`. The reported restore exercise may have used and later removed a snapshot; no retained snapshot or schedule is currently visible, and the restoration result cannot be independently confirmed from the current inventory.
- **VPC:** one VPC, six subnets, one route table; an active internet gateway route and automatic public IPv4 assignment were confirmed for the instance subnet. No NAT gateway, Elastic IP, load balancer, RDS instance, or VPC Flow Log was found in `us-east-1`.
- **Logging and monitoring:** no CloudTrail trail, CloudWatch alarm, or CloudWatch Logs group was found in `us-east-1`. CloudTrail Event history returned recent management events, but that does not prove a long-term trail or CloudWatch delivery exists. There is no configured trail destination or application log forwarding visible in this region.
- **Other requested services:** no S3 buckets globally; no CloudFront distribution; no Route 53 hosted zones; no REST or HTTP API Gateway APIs; no SSM parameters; no Secrets Manager secrets; no ACM certificates in `us-east-1`; and no regional or CloudFront-scope WAF web ACL in `us-east-1`. Amazon Location returned zero maps, place indexes, trackers, geofence collections, and route calculators in `us-east-1`. No Lambda functions or SNS topics were found in any of the 17 enabled regions. No GuardDuty status could be obtained: the API returned `SubscriptionRequiredException` in each region, so this is **unverified**, not evidence that GuardDuty is disabled. Cognito could not be queried because the AWS connector does not support its API; no Cognito integration was found in the application source.
- **IAM account security:** the IAM account-summary field `AccountMFAEnabled` is `1`, indicating root MFA is enabled. The EC2 instance has no attached role. Daily operator access should continue to avoid root credentials.
- **Cost controls:** one monthly cost budget is configured at **$10**, with actual-spend notifications at **80% and 100%**; each notification has one subscriber. This is above the stated $5 target. Cost Explorer reported nearly zero recorded unblended cost for 1–17 December, while its forecast for 18–31 December was **$5.86**. That is a changing usage forecast, not a final bill; credits, free-tier eligibility, billing latency, taxes, and future use can affect the result. Review actual Cost Explorer and the invoice before making cost decisions.
- **Application runtime and data:** AWS control-plane APIs do not establish whether the EC2-hosted MariaDB or Spring service is healthy, nor whether it contains unique data. No remote host command was run. The latest application deployment is still owner-reported as Vercel/TiDB; verify the production source of truth before stopping or repurposing EC2.

The current findings supersede earlier historical claims where they conflict. In particular, no retained EBS snapshots or snapshot lifecycle policy were found, there is no CloudTrail trail in `us-east-1`, and no CloudWatch alarm/log group was found there. GuardDuty and Cognito remain unverified because the AWS connector could not query those services.

## Current application and proposed AWS architecture

```mermaid
flowchart LR
  U[User browser] -->|HTTPS| V[Vercel frontend]
  V -->|/api rewrite over HTTPS| B[Vercel Spring Boot backend]
  B -->|MySQL protocol / TLS as configured| T[TiDB Cloud]
  B -. optional operational export only .-> S3[S3 private reports bucket]

  subgraph Existing AWS host, state needs live inspection
    N[Nginx] --> J[Spring Boot on EC2]
    J --> M[MariaDB on EC2]
    E[EBS root volume] -. snapshots .-> Snap[EBS snapshots]
  end
```

Do not combine the two deployment paths casually. **Recommended immediate plan:** keep the currently reported Vercel/TiDB path as the application deployment and audit/contain the old EC2 path before deciding whether it is still needed. If AWS hosting is an explicit requirement, choose one migration target and test the database move separately. A minimal single-host AWS design is Nginx on EC2 serving the static frontend and proxying `/api` to Spring Boot bound to loopback; MariaDB should also bind to loopback if colocated, otherwise remain on a private network. Keep HTTP/HTTPS public, SSH restricted, and 3306/8080 private. This single-instance design is a learning/staging setup, not highly available.

```mermaid
flowchart LR
  U[Browser] -->|HTTPS| N[Nginx on EC2]
  N -->|static files| F[HTML/CSS/JavaScript]
  N -->|127.0.0.1| J[Spring Boot API]
  J -->|loopback or private network| DB[MariaDB]
  J --> CW[CloudWatch logs and alarms]
  J -. selected non-sensitive exports .-> S3[S3, optional]
  CT[CloudTrail management events] --> S3
  EC2[EC2 and EBS] -. scheduled snapshots .-> EB[EBS snapshots]
  IAM[IAM instance role] --> J
```

The diagram is a proposal, not a claim that these paths are deployed. EBS snapshots protect block-volume state; they are not a substitute for transactionally consistent database dumps and a tested database restore. TiDB's reported backup/restore is a provider-side database capability, not an AWS backup.

## Requested service status and recommendation

“No integration in source” means no application-side implementation was found. The live statuses below come from read-only AWS API calls on 17 December 2026: EC2/EBS/SNS/Lambda inventory covered all 17 enabled regions; other regional service checks are scoped to `us-east-1`, and global S3/CloudFront/Route 53 listings are account-wide.

| Service | Evidence and actual status | Purpose and recommendation |
|---|---|---|
| EC2 | **Configured and API-verified:** one running `t3.micro`, status checks okay; no instance role; IMDSv2 required; detailed monitoring disabled. | Reuse only if selecting AWS as the active backend host. Runtime Java/app state still needs host-level verification. |
| EBS | **Configured and API-verified:** one attached encrypted 8 GiB `gp3` volume, AWS-managed KMS key. | Keep existing volume; check disk usage on-host before deciding on capacity. |
| EBS snapshots | **No retained snapshots found** in 17 regions. Restore exercise remains owner-reported, not currently verifiable. | Establish a short retention schedule only after identifying unique data and estimating cost; test restore in isolation. |
| VPC / security groups | **API-verified:** one VPC, six subnets, one route table; attached group permits public 80/443 and restricted SSH, with no public 3306/8080. A separate unattached group permits world-open SSH. | Do not attach the unused open-SSH group. Confirm the restricted SSH source is still the correct administrator address. |
| IAM | **API-verified:** account-summary reports root MFA enabled; EC2 has no instance profile. | Continue using MFA and least-privilege operator access; attach a scoped role only if application calls to AWS are implemented. |
| S3 | **No buckets found globally.** No application integration in source. | Optional for sanitized exports only. Block public access, apply lifecycle rules, and avoid secrets/tokens/OTPs/raw sensitive logs. |
| Secrets Manager | **No secrets found in `us-east-1`**; no source integration. | Not recommended under $5: one secret costs about $0.40/month plus API calls. |
| Systems Manager Parameter Store | **No parameters found in `us-east-1`**; no source integration. | Standard parameters have no parameter-storage charge; `SecureString` uses KMS. Could be a later secret option if a scoped role and app retrieval are implemented. |
| KMS | **EBS uses an enabled AWS-managed key.** No application encryption integration found. | Keep AWS-managed keys. Avoid creating customer-managed keys without a concrete need and budget approval. |
| CloudWatch | **No alarms or log groups found in `us-east-1`;** EC2 detailed monitoring is disabled. | Add only necessary alarms/log groups with short retention after estimating ingestion. |
| CloudTrail | **No trail found in `us-east-1`.** Owner previously viewed Event history, which is not the same as an ongoing trail. | Consider one multi-region management-event trail to private S3 after discussing storage/retention. Avoid data events/Insights. |
| GuardDuty | **Unverified:** ListDetectors failed with `SubscriptionRequiredException` across 17 regions. | Check manually in the console; do not enable until eligibility and recurring cost are known. |
| AWS WAF | **No regional or CloudFront-scope ACL found in `us-east-1`.** | Defer. Through 31 Jan 2027 pay-as-you-go starts at $5/ACL + $1/rule + requests; new pricing starts 1 Feb 2027 and is about $7.30/month per continuously protected resource plus requests. |
| CloudFront | **No distribution found.** Current frontend is reported on Vercel. | Optional only if selecting an AWS edge-hosting path; test origin, caching, and CORS behavior first. |
| Route 53 | **No hosted zones found.** User prefers free external DNS. | Not required for an externally hosted free DNS name. A Route 53 public hosted zone starts at $0.50/month; domain registration is additional. |
| ACM | **No certificates found in `us-east-1`.** Historical EC2 TLS used Let's Encrypt according to tracker. | Keep automated Let's Encrypt for direct EC2 Nginx unless changing to an ACM-supported endpoint such as CloudFront/API Gateway/ELB. |
| API Gateway | **No REST or HTTP APIs found in `us-east-1`.** Nginx was previously used as the reverse proxy; app is now reported on Vercel. | Do not add it absent a requirement; it would duplicate the gateway role and add cost/complexity. |
| Cognito | **Unverified:** AWS connector does not support Cognito inventory calls. No user pool integration was found in source; custom BCrypt/opaque-token auth is implemented. | Do not replace authentication for this scope; preserve tenant/session/containment semantics. |
| Amazon Location | **No maps/place indexes/trackers/geofence collections/route calculators found in `us-east-1`.** Only a `GeolocationProvider` abstraction and disabled implementation exist; no AWS client/provider. | Defer until privacy review and feature-quality tests. IP location is approximate; browser location requires consent. |
| Geofencing | No tenant geofence configuration or evaluator found. | Not currently justified; location changes alone should not block accounts. |
| Lambda | **No functions found** in 17 regions. Prompt reports a previous S3-triggered experiment, but no current resources or code were found. | Do not duplicate synchronous Spring Boot work; consider only for a demonstrated async need. |
| SNS | **No topics found** in 17 regions. Prompt reports an earlier TopicArn error. | Optional for generic administrator alerts only, never recovery codes or credentials. |
| AWS Budgets | **API-verified:** one $10 monthly cost budget with actual-spend notifications at 80% and 100%, one subscriber each. | Existing alerts are useful, but the limit is above the $5 target. Review forecast and decide whether to lower it; no change made. |

## Cost estimate for `us-east-1`

Costs below are USD estimates, not a quote or a statement about the account bill. They exclude taxes and depend on usage, existing credits, the exact resource state, and account eligibility. AWS's Free Tier/credits have eligibility and duration rules; do not treat them as permanent guaranteed discounts.

### Existing EC2-hosted baseline if left on continuously

| Item | Approximate monthly amount | Assumptions |
|---|---:|---|
| Linux `t3.micro` | $7.59 | $0.0104/hour × 730 hours, On-Demand `us-east-1`; CPU surplus credits may add cost in Unlimited mode. |
| Public IPv4 | $3.65 | $0.005/hour × 730 hours if not covered by eligible allowance/credits. |
| 8 GiB gp3 EBS | $0.64 | $0.08/GB-month estimate; provisioned baseline IOPS/throughput included. EBS continues charging while EC2 is stopped. |
| One snapshot | $0–$0.40+ | $0.05/GB-month standard tier times stored snapshot blocks; incremental history/retention can add more. |
| Data transfer, CPU credits, logs, requests, tax | Variable | Must inspect Cost Explorer and the bill. |
| **Indicative floor** | **about $11.88/month before snapshots and variable charges** | Assumes no free allowance, no credits, no extra CPU credits, no data egress, no tax. |

This means an always-on EC2 host with a public IPv4 cannot reliably fit a $5/month target at list rates. However, live Cost Explorer currently reports nearly zero recorded unblended costs through 17 December and forecasts $5.86 for 18–31 December. Credits/free-tier eligibility, billing latency, and taxes could explain the difference, but were not inspected; the estimate is not a final invoice. Confirm the actual bill and available credits before relying on a sub-$5 cost.

### Optional additions and usage prices

| Service/capability | Indicative price in this use | Budget guidance |
|---|---:|---|
| Basic CloudWatch EC2 metrics | Common basic metrics are included; custom detailed monitoring, alarms and logs can be billed | Keep basic metrics; use short retention and low-volume logs. Cost depends on current account allowances and configuration. |
| CloudTrail event history | $0 for recent management-event history | No action required. |
| One ongoing management-event trail copy | $0 CloudTrail delivery per region; S3 storage/requests extra | A few MB of logs should be low cost, but inspect retention and encryption options. |
| S3 Standard | Roughly $0.023/GB-month in `us-east-1`, plus requests and transfer | At 1 GB storage, about $0.02 before requests; avoid duplicate backups. |
| Standard SSM Parameter Store | $0 storage at standard tier/standard throughput; KMS API use may be billed beyond applicable free allowance | Lowest-cost managed secret option if implementation is added. |
| Secrets Manager | About $0.40 per secret-month plus $0.05/10,000 API calls | One secret exceeds a $0.10 remaining budget. |
| AWS-managed KMS key | No monthly key charge; API use can be charged | Use service-managed keys already available. |
| Customer-managed KMS key | $1/key-month plus API use; rotation may add charges | Avoid at this budget. |
| CloudWatch Logs | Usage/retention/query based | Not safe to estimate without event volume; cap retention and avoid verbose/debug logs. |
| GuardDuty | Usage-based; first 30 days may be free if never enabled before | Can exceed budget; do not enable until its console estimate is reviewed. |
| WAF (to 31 Jan 2027) | $5 per ACL + $1 per rule + requests; managed rule groups may add $1 each | Already over budget at minimum (ACL and one rule: $6 plus requests). New pricing begins 1 Feb 2027. |
| WAF (from 1 Feb 2027) | $0.01/hour/resource (~$7.30/mo) + $0.60/million base requests | Over budget for a continuously protected resource. |
| CloudFront flat-rate Free plan | Advertised at $0/month within its plan's usage allowance | Worth evaluating only if it becomes the actual frontend edge. Free plan currently includes WAF/DDoS and limited rules; verify limits and account eligibility in console. |
| Route 53 hosted zone | $0.50/zone-month plus queries | Skip when an external free DNS provider works. A paid domain is separate. |
| ACM public certificate on supported integrations | $0 for public certificate; attached service may cost | Certificate does not make EC2/Nginx TLS deployment automatic. |
| API Gateway | Usage-priced; REST example $3.50/million requests plus transfer; HTTP APIs have separate rates | Unneeded while Nginx/Vercel is the gateway. |
| Cognito | 10,000 MAUs free for eligible Lite/Essentials direct/social users; SMS billed | Not worth migrating the custom identity workflow solely to count as AWS integration. |
| Lambda | First 1M requests and 400,000 GB-seconds/month at no charge under the listed free tier; beyond that $0.20/M requests plus duration | Only use for low-volume async jobs, without provisioned concurrency. |
| SNS | Free allowances depend on endpoint; standard request/delivery rates apply beyond them | Admin alerts may be negligible at low volume; SMS costs vary. |
| Amazon Location | First three months may have usage-limited free trial; then API-dependent | Not budgetable until the exact APIs and login volume are chosen. |

### Budget conclusion

The complete AWS architecture requested cannot be promised at $5/month. A continuously running `t3.micro`, public IPv4, and EBS already project to roughly $11.88/month before snapshot storage and variable charges, if no eligible allowance or credits apply. Keep AWS integrations minimal and measure the actual account bill. The only plausible sub-$5 AWS posture is to avoid a continuously running EC2/public-IP stack or rely on account-specific credits/allowances, which is not a stable baseline. Do not add WAF, Secrets Manager, Route 53 hosted zone, or customer-managed KMS keys under the current cap.

## Prioritized issues

**Critical for a safe AWS decision:**

- Confirm the actual active hosting and database path. Vercel/TiDB and EC2/MariaDB must not be treated as one environment.
- Confirm whether any production data exists only on the old EC2/MariaDB or the current TiDB database. Do not stop or retire the EC2 host until this is known.
- Reconcile the contradictory EBS restore evidence and test database backup restoration separately from a volume restore.

**High:**

- No retained EBS snapshots, AWS Backup plan/vault, or EBS snapshot lifecycle policy are currently visible in `us-east-1`; if EC2/MariaDB contains needed data, establish and test an approved backup before maintenance or migration.
- No CloudTrail trail, CloudWatch alarms/log groups, or VPC Flow Logs were found in `us-east-1`; GuardDuty and Cognito could not be queried through this connector.
- Verify DB bind address, backend bind address, Java version, systemd environment permissions, and Nginx/TLS status on the host.
- Add monitoring/alerts with capped log retention if EC2 remains active.
- Confirm recovery code delivery, login/recovery throttling, and ML shadow-mode status at the application level; these are not supplied by AWS services.

**Medium:**

- No infrastructure-as-code, reproducible deployment config, or AWS SDK integration exists in the checked repository.
- No CloudWatch agent config, CloudTrail trail-as-code, S3 export design, or automated retention policy exists in source.
- No EBS backup or AWS monitoring automation is defined in the repository.

## Recommended work sequence

1. **Read-only AWS inventory:** completed for the current scope. Review the findings and confirm any account credits/free-tier eligibility in Billing; the GuardDuty API still needs manual console review.
2. **Choose the deployment source of truth:** decide whether the running product remains Vercel/TiDB or is intentionally migrated to EC2/MariaDB. Preserve both until backups and data ownership are established.
3. **If retaining EC2:** verify service/JDBC environment and Java 17; ensure Nginx is serving the intended frontend; keep 3306/8080 private; validate HTTPS. Correct only after review and approval for any AWS changes.
4. **Low-cost controls:** use free Budgets alerts and existing CloudTrail Event history; inspect existing snapshot schedule; select one short-retention backup strategy and validate restores in isolation.
5. **Monitoring:** add only required CloudWatch log groups/alarms after checking current allowance and estimated ingestion. Use a short explicit retention period.
6. **Optional integrations:** consider SSM SecureString for configuration; S3 for non-sensitive exports; Lambda/SNS only for a real async notification need. Revisit GuardDuty and WAF only after a cost review and approval.
7. **Application integrations later:** implement a minimal AWS SDK adapter only when the chosen service has a concrete application need, with IAM role auth, tenant-scoped authorization, tests, bounded retries, and failure-safe behavior.

No commands or infrastructure actions are authorized or needed for this audit. Do not run deployment, creation, deletion, or service-enable commands until the inventory and cost plan are approved.

## Evidence and pricing references

Prices are live AWS list-price references checked 17 December 2026 and can change. The calculator using the account's actual usage is authoritative for planning; the bill is authoritative for actual cost.

- [EC2 On-Demand pricing](https://aws.amazon.com/ec2/pricing/on-demand/) and [t3.micro `us-east-1` price reference](https://docs.aws.amazon.com/prescriptive-guidance/latest/optimize-costs-microsoft-workloads/right-size-selection.html)
- [VPC public IPv4 pricing](https://aws.amazon.com/vpc/pricing/)
- [EBS pricing](https://aws.amazon.com/ebs/pricing/) and [snapshot standard tier pricing](https://docs.aws.amazon.com/ebs/latest/userguide/snapshot-archive-pricing.html)
- [S3 pricing](https://aws.amazon.com/s3/pricing/)
- [CloudWatch pricing](https://aws.amazon.com/cloudwatch/pricing/)
- [CloudTrail pricing](https://aws.amazon.com/cloudtrail/pricing/)
- [GuardDuty pricing](https://aws.amazon.com/guardduty/pricing/)
- [AWS WAF pricing](https://aws.amazon.com/waf/pricing/)
- [CloudFront pricing](https://aws.amazon.com/cloudfront/pricing/) and [flat-rate plan details](https://docs.aws.amazon.com/AmazonCloudFront/latest/DeveloperGuide/flat-rate-pricing-plan.html)
- [Systems Manager Parameter Store pricing](https://aws.amazon.com/systems-manager/pricing/) and [Secrets Manager pricing](https://aws.amazon.com/secrets-manager/pricing/)
- [KMS pricing](https://aws.amazon.com/kms/pricing/)
- [Route 53 pricing](https://aws.amazon.com/route53/pricing/)
- [ACM pricing](https://aws.amazon.com/certificate-manager/pricing/)
- [API Gateway pricing](https://aws.amazon.com/api-gateway/pricing/)
- [Cognito pricing](https://aws.amazon.com/cognito/pricing/)
- [Lambda pricing](https://aws.amazon.com/lambda/pricing/)
- [SNS pricing](https://aws.amazon.com/sns/pricing/)
- [Amazon Location pricing](https://aws.amazon.com/location/pricing/)
- [AWS Budgets pricing](https://aws.amazon.com/aws-cost-management/aws-budgets/pricing/)

## Exact next step

Review and decide which environment is the product's source of truth: the reported Vercel/TiDB deployment or the separate EC2/MariaDB deployment. Before any host retirement or migration, verify whether EC2/MariaDB contains unique data. Also review Billing for remaining credits/allowances and open GuardDuty in the console to confirm its state and displayed estimate. Do not share passwords, private keys, tokens, database hashes, or secret values.

The inventory and plan are ready for review. No AWS infrastructure changes should be made until you approve the chosen target and cost plan.
