locals {
  name_prefix        = "ato-containment"
  log_group_name     = "/${local.name_prefix}/application"
  backup_bucket_name = "${local.name_prefix}-backup-${data.aws_caller_identity.current.account_id}-${var.aws_region}"
  trail_bucket_name  = "${local.name_prefix}-cloudtrail-${data.aws_caller_identity.current.account_id}-${var.aws_region}"
}

resource "aws_iam_role" "ec2" {
  count = var.enable_instance_role ? 1 : 0
  name  = "${local.name_prefix}-ec2-instance"

  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Principal = { Service = "ec2.amazonaws.com" }
      Action    = "sts:AssumeRole"
    }]
  })
}

resource "aws_iam_role_policy_attachment" "ssm_core" {
  count      = var.enable_instance_role ? 1 : 0
  role       = aws_iam_role.ec2[0].name
  policy_arn = "arn:aws:iam::aws:policy/AmazonSSMManagedInstanceCore"
}

resource "aws_iam_role_policy" "cloudwatch_agent_logs" {
  count = var.enable_instance_role && var.enable_monitoring ? 1 : 0
  name  = "${local.name_prefix}-cloudwatch-log-write"
  role  = aws_iam_role.ec2[0].id

  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect = "Allow"
      Action = ["logs:CreateLogStream", "logs:PutLogEvents", "logs:DescribeLogStreams"]
      Resource = "arn:aws:logs:${var.aws_region}:${data.aws_caller_identity.current.account_id}:log-group:${local.log_group_name}:*"
    }]
  })
}

resource "aws_iam_instance_profile" "ec2" {
  count = var.enable_instance_role ? 1 : 0
  name  = "${local.name_prefix}-ec2-instance"
  role  = aws_iam_role.ec2[0].name
}

resource "aws_s3_bucket" "backup" {
  count         = var.enable_backup_bucket ? 1 : 0
  bucket        = local.backup_bucket_name
  force_destroy = false
}

resource "aws_s3_bucket_public_access_block" "backup" {
  count                   = var.enable_backup_bucket ? 1 : 0
  bucket                  = aws_s3_bucket.backup[0].id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "backup" {
  count  = var.enable_backup_bucket ? 1 : 0
  bucket = aws_s3_bucket.backup[0].id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_versioning" "backup" {
  count  = var.enable_backup_bucket ? 1 : 0
  bucket = aws_s3_bucket.backup[0].id
  versioning_configuration {
    status = "Enabled"
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "backup" {
  count  = var.enable_backup_bucket ? 1 : 0
  bucket = aws_s3_bucket.backup[0].id

  rule {
    id     = "expire-approved-exports"
    status = "Enabled"
    filter {
      prefix = "database-exports/"
    }
    expiration {
      days = var.backup_retention_days
    }
    noncurrent_version_expiration {
      noncurrent_days = var.backup_retention_days
    }
  }
}

resource "aws_s3_bucket" "trail" {
  count         = var.enable_cloudtrail ? 1 : 0
  bucket        = local.trail_bucket_name
  force_destroy = false
}

resource "aws_s3_bucket_public_access_block" "trail" {
  count                   = var.enable_cloudtrail ? 1 : 0
  bucket                  = aws_s3_bucket.trail[0].id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_server_side_encryption_configuration" "trail" {
  count  = var.enable_cloudtrail ? 1 : 0
  bucket = aws_s3_bucket.trail[0].id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
  }
}

resource "aws_s3_bucket_lifecycle_configuration" "trail" {
  count  = var.enable_cloudtrail ? 1 : 0
  bucket = aws_s3_bucket.trail[0].id

  rule {
    id     = "expire-management-logs"
    status = "Enabled"
    filter {
      prefix = "AWSLogs/"
    }
    expiration {
      days = 90
    }
  }
}

resource "aws_s3_bucket_policy" "trail" {
  count  = var.enable_cloudtrail ? 1 : 0
  bucket = aws_s3_bucket.trail[0].id
  policy = data.aws_iam_policy_document.trail_bucket[0].json
}

data "aws_iam_policy_document" "trail_bucket" {
  count = var.enable_cloudtrail ? 1 : 0

  statement {
    sid       = "AllowCloudTrailAclCheck"
    effect    = "Allow"
    actions   = ["s3:GetBucketAcl"]
    resources = [aws_s3_bucket.trail[0].arn]
    principals {
      type        = "Service"
      identifiers = ["cloudtrail.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceArn"
      values   = ["arn:aws:cloudtrail:${var.aws_region}:${data.aws_caller_identity.current.account_id}:trail/${local.name_prefix}-management"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceAccount"
      values   = [data.aws_caller_identity.current.account_id]
    }
  }

  statement {
    sid       = "AllowCloudTrailLogDelivery"
    effect    = "Allow"
    actions   = ["s3:PutObject"]
    resources = ["${aws_s3_bucket.trail[0].arn}/AWSLogs/${data.aws_caller_identity.current.account_id}/*"]
    principals {
      type        = "Service"
      identifiers = ["cloudtrail.amazonaws.com"]
    }
    condition {
      test     = "StringEquals"
      variable = "s3:x-amz-acl"
      values   = ["bucket-owner-full-control"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceArn"
      values   = ["arn:aws:cloudtrail:${var.aws_region}:${data.aws_caller_identity.current.account_id}:trail/${local.name_prefix}-management"]
    }
    condition {
      test     = "StringEquals"
      variable = "aws:SourceAccount"
      values   = [data.aws_caller_identity.current.account_id]
    }
  }

  statement {
    sid       = "DenyUnencryptedTransport"
    effect    = "Deny"
    actions   = ["s3:*"]
    resources = [aws_s3_bucket.trail[0].arn, "${aws_s3_bucket.trail[0].arn}/*"]
    principals {
      type        = "*"
      identifiers = ["*"]
    }
    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_cloudtrail" "management" {
  count                         = var.enable_cloudtrail ? 1 : 0
  name                          = "${local.name_prefix}-management"
  s3_bucket_name                = aws_s3_bucket.trail[0].id
  include_global_service_events = true
  is_multi_region_trail         = true
  enable_logging                = true
  enable_log_file_validation    = true

  depends_on = [aws_s3_bucket_policy.trail]
}

resource "aws_cloudwatch_log_group" "application" {
  count             = var.enable_monitoring ? 1 : 0
  name              = local.log_group_name
  retention_in_days = 14
}

resource "aws_sns_topic" "alerts" {
  count = var.enable_monitoring ? 1 : 0
  name  = "${local.name_prefix}-alerts"
}

resource "aws_sns_topic_subscription" "email" {
  count     = var.enable_monitoring && var.sns_email_endpoint != "" ? 1 : 0
  topic_arn = aws_sns_topic.alerts[0].arn
  protocol  = "email"
  endpoint  = var.sns_email_endpoint
}

resource "aws_cloudwatch_metric_alarm" "cpu" {
  count               = var.enable_monitoring && var.instance_id != "" ? 1 : 0
  alarm_name          = "${local.name_prefix}-high-cpu"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  metric_name         = "CPUUtilization"
  namespace           = "AWS/EC2"
  period              = 300
  statistic           = "Average"
  threshold           = 80
  alarm_description   = "EC2 average CPU exceeds 80 percent for two periods."
  alarm_actions       = [aws_sns_topic.alerts[0].arn]
  dimensions          = { InstanceId = var.instance_id }
}

resource "aws_cloudwatch_metric_alarm" "instance_status" {
  count               = var.enable_monitoring && var.instance_id != "" ? 1 : 0
  alarm_name          = "${local.name_prefix}-instance-status-check"
  comparison_operator = "GreaterThanThreshold"
  evaluation_periods  = 2
  metric_name         = "StatusCheckFailed"
  namespace           = "AWS/EC2"
  period              = 300
  statistic           = "Maximum"
  threshold           = 0
  alarm_description   = "EC2 instance status check failed."
  alarm_actions       = [aws_sns_topic.alerts[0].arn]
  dimensions          = { InstanceId = var.instance_id }
}

resource "aws_cloudwatch_log_metric_filter" "containment" {
  count          = var.enable_monitoring ? 1 : 0
  name           = "${local.name_prefix}-account-containment"
  log_group_name = aws_cloudwatch_log_group.application[0].name
  pattern        = "\"Security event: type=ACCOUNT_CONTAINED\""

  metric_transformation {
    name      = "AccountContainmentEvents"
    namespace = "ATOContainment/Security"
    value     = "1"
  }
}

resource "aws_cloudwatch_metric_alarm" "containment" {
  count               = var.enable_monitoring ? 1 : 0
  alarm_name          = "${local.name_prefix}-account-contained"
  comparison_operator = "GreaterThanOrEqualToThreshold"
  evaluation_periods  = 1
  metric_name         = aws_cloudwatch_log_metric_filter.containment[0].metric_transformation[0].name
  namespace           = aws_cloudwatch_log_metric_filter.containment[0].metric_transformation[0].namespace
  period              = 60
  statistic           = "Sum"
  threshold           = 1
  alarm_description   = "A contained account event was written; review tenant-scoped audit events."
  alarm_actions       = [aws_sns_topic.alerts[0].arn]
}

resource "aws_cloudwatch_event_rule" "sensitive_management_changes" {
  count       = var.enable_monitoring && var.enable_cloudtrail ? 1 : 0
  name        = "${local.name_prefix}-sensitive-management-changes"
  description = "Detect selected IAM, security-group, and EC2 management changes."
  event_pattern = jsonencode({
    source      = ["aws.iam", "aws.ec2"]
    detail-type = ["AWS API Call via CloudTrail"]
    detail = {
      eventSource = ["iam.amazonaws.com", "ec2.amazonaws.com"]
      eventName = [
        "PutRolePolicy", "AttachRolePolicy", "CreateAccessKey", "AuthorizeSecurityGroupIngress",
        "RevokeSecurityGroupIngress", "RunInstances", "StopInstances", "TerminateInstances"
      ]
    }
  })
}

resource "aws_cloudwatch_event_target" "management_changes_alert" {
  count     = var.enable_monitoring && var.enable_cloudtrail ? 1 : 0
  rule      = aws_cloudwatch_event_rule.sensitive_management_changes[0].name
  target_id = "send-to-ato-alerts"
  arn       = aws_sns_topic.alerts[0].arn
}

resource "aws_sns_topic_policy" "eventbridge_publish" {
  count  = var.enable_monitoring && var.enable_cloudtrail ? 1 : 0
  arn    = aws_sns_topic.alerts[0].arn
  policy = data.aws_iam_policy_document.eventbridge_publish[0].json
}

data "aws_iam_policy_document" "eventbridge_publish" {
  count = var.enable_monitoring && var.enable_cloudtrail ? 1 : 0

  statement {
    sid       = "AllowProjectEventRule"
    effect    = "Allow"
    actions   = ["SNS:Publish"]
    resources = [aws_sns_topic.alerts[0].arn]
    principals {
      type        = "Service"
      identifiers = ["events.amazonaws.com"]
    }
    condition {
      test     = "ArnEquals"
      variable = "aws:SourceArn"
      values   = [aws_cloudwatch_event_rule.sensitive_management_changes[0].arn]
    }
  }
}

