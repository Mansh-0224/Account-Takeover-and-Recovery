# AWS Cost Review

## Budget conclusion

The stated target is about **$5 USD per month**. The previously reported always-on Linux `t3.micro` and public IPv4 alone are about **$11.24/month** at the listed us-east-1 rates (`$0.0104/hour` plus `$0.005/hour` over 730 hours), before the 8 GiB EBS volume, snapshots, data transfer, CPU credits, taxes, or other usage. Therefore the current EC2 arrangement does not reliably fit the target at list price. Account credits and free-tier eligibility may change the bill; check Billing rather than assuming them.

Terraform integration switches default to `false`; this avoids unintended provisioning but does not establish a no-cost architecture.

## Service guidance

| Service | Use here | Cost guidance | Decision |
|---|---|---|---|
| Systems Manager Parameter Store | Small set of EC2 configuration secrets | Standard parameters have no storage charge at standard throughput; KMS/API conditions can affect cost | Prefer over Secrets Manager if EC2 remains and app retrieves secrets via instance role |
| Secrets Manager | Managed secret rotation | Starts at about $0.40 per secret-month plus API requests | Avoid for this budget unless rotation is required |
| CloudWatch | Short-retention logs and a few alarms | Basic EC2 metrics and some free allowances exist; log ingestion, storage, custom metrics and alarms can exceed included use | Enable only after setting retention and reviewing bill |
| SNS | Generic admin alert email | Low-volume email notifications may fit included allowance; SMS varies by destination | Optional; never send recovery codes or sensitive user details |
| CloudTrail | First copy of management events | Event history is free; first ongoing management-event copy is free, but S3 storage/requests apply | Optional single trail after checking for an existing one; no data events by default |
| EventBridge | Route selected AWS management events to SNS | Event volume and target delivery affect cost; state-change events may be free | Optional and narrowly filtered |
| S3 | Private approved database export | Storage, requests, retrieval and transfer are usage-priced | Optional; existing TiDB-managed backups may be adequate if restore tests pass |
| GuardDuty | Threat detection | Usage-priced and can exceed a small budget | Defer until account pricing estimate is reviewed |
| WAF | Web request filtering | A continuously protected resource is above this budget at published rates | Do not add under current cap |
| CloudFront | Static-site delivery/edge | Free plan may be available within limits; verify eligibility and limits | Consider only if replacing Vercel, not alongside it by default |
| Route 53 | DNS hosting | Public hosted zone has a monthly charge; registration is separate | Keep external free DNS if it meets requirements |
| ACM | Managed TLS for supported integrated services | Public certificates are free; load balancers/API edge services can cost | Not a direct replacement for the existing Nginx certificate file |
| API Gateway | API edge/routing | Usage-priced | Not needed while Nginx/Vercel provides the gateway |
| Cognito | Managed identity | MAU/pricing tiers and SMS apply; migration has substantial application impact | Do not replace the existing auth/session model |
| Amazon Location/geofencing | Consent-based location intelligence | API usage-priced | Defer; current app has no reliable location source |

These are planning notes, not a cost quote. Verify current us-east-1 price and account allowances before enabling a service. The existing EC2 host, TiDB plan, Vercel plan, credits, and monthly bill must be considered together.

## Official pricing sources

- [EC2 T3 pricing](https://aws.amazon.com/ec2/instance-types/t3/)
- [Public IPv4 pricing](https://aws.amazon.com/vpc/pricing/)
- [Systems Manager Parameter Store pricing](https://aws.amazon.com/systems-manager/pricing/)
- [CloudWatch pricing](https://aws.amazon.com/cloudwatch/pricing/)
- [CloudTrail pricing](https://aws.amazon.com/cloudtrail/pricing/)
- [SNS pricing](https://aws.amazon.com/sns/pricing/)
- [S3 pricing](https://aws.amazon.com/s3/pricing/)
- [GuardDuty pricing](https://aws.amazon.com/guardduty/pricing/)
- [WAF pricing](https://aws.amazon.com/waf/pricing/)
- [CloudFront pricing](https://aws.amazon.com/cloudfront/pricing/)
- [Route 53 pricing](https://aws.amazon.com/route53/pricing/)
- [ACM pricing](https://aws.amazon.com/certificate-manager/pricing/)
- [API Gateway pricing](https://aws.amazon.com/api-gateway/pricing/)
- [Cognito pricing](https://aws.amazon.com/cognito/pricing/)
- [Amazon Location pricing](https://aws.amazon.com/location/pricing/)
