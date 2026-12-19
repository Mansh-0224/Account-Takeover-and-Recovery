output "ec2_instance_profile_name" {
  description = "Profile to review and explicitly attach to the existing EC2 instance."
  value       = try(aws_iam_instance_profile.ec2[0].name, null)
}

output "application_log_group_name" {
  description = "Short-retention CloudWatch Logs group for the configured agent."
  value       = try(aws_cloudwatch_log_group.application[0].name, null)
}

output "alert_topic_arn" {
  description = "SNS topic used by the optional alarms and EventBridge rule."
  value       = try(aws_sns_topic.alerts[0].arn, null)
}

output "backup_bucket_name" {
  description = "Private bucket name for approved, sanitized database exports."
  value       = try(aws_s3_bucket.backup[0].id, null)
}

output "cloudtrail_bucket_name" {
  description = "Private destination for the optional management-event trail."
  value       = try(aws_s3_bucket.trail[0].id, null)
}
