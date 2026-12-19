variable "aws_region" {
  description = "AWS region used for optional project integrations."
  type        = string
  default     = "us-east-1"
}

variable "enable_instance_role" {
  description = "Create an EC2 role and instance profile with Systems Manager core permissions."
  type        = bool
  default     = false
}

variable "enable_monitoring" {
  description = "Create the project log group, CPU/status alarms, and an SNS topic."
  type        = bool
  default     = false
}

variable "enable_backup_bucket" {
  description = "Create an encrypted private S3 bucket for approved database exports."
  type        = bool
  default     = false
}

variable "enable_cloudtrail" {
  description = "Create a multi-region management-event trail and its private S3 destination."
  type        = bool
  default     = false
}

variable "instance_id" {
  description = "Existing EC2 instance identifier used for optional CloudWatch alarms."
  type        = string
  default     = ""
}

variable "sns_email_endpoint" {
  description = "Optional administrator email for an SNS subscription; confirmation is required."
  type        = string
  default     = ""
}

variable "backup_retention_days" {
  description = "Number of days to retain objects in the optional application backup bucket."
  type        = number
  default     = 30

  validation {
    condition     = var.backup_retention_days >= 1 && var.backup_retention_days <= 365
    error_message = "Backup retention must be between 1 and 365 days."
  }
}
