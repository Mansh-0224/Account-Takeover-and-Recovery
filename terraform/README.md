# Terraform

This directory contains optional AWS integrations for the existing EC2 deployment. Every `enable_*` variable defaults to `false`, and the configuration does not recreate or automatically attach to the existing EC2 instance. No Terraform apply has been run by this project work.

The definitions can prepare an EC2 instance profile for Systems Manager, short-retention CloudWatch logs and alarms, an SNS topic, selected EventBridge management events, a management-event CloudTrail trail, and a private S3 export bucket. EventBridge rules are enabled only when both monitoring and CloudTrail are enabled; CloudTrail must actively log management events for those API-call events to arrive. The definitions do not implement application-side AWS secret retrieval, install the CloudWatch agent, export TiDB data, or verify any AWS service.

## Local validation

Install Terraform CLI 1.6 or newer, then from this directory run:

```sh
terraform fmt -check -recursive
terraform init -backend=false
terraform validate
terraform plan
```

The default plan should create no resources. To inspect optional resources without applying them, create a local `*.tfvars` file outside the repository and set a feature variable only after reviewing cost and resource ownership. Never include credentials in Terraform variables or state. Do not run `terraform apply` against the production account without separate approval, a current inventory, a reviewed plan, and a rollback procedure.

The repository workflow runs formatting, validation, Checkov, and secret scanning. It does not have AWS credentials and does not deploy infrastructure.
