# AWS Deployment Guide

## Current deployment decision

The owner reports the frontend and backend currently work through Vercel with TiDB Cloud. Keep that deployment available until an AWS-hosted frontend and API are externally verified. The existing EC2/Nginx host was previously running the backend, but this repository does not prove its current state.

## Vercel backend build configuration

`backend/vercel.json` now declares `Dockerfile.vercel` as the container service entrypoint and routes the backend project requests to that service. The local change is not deployed. Vercel's container runtime and Services configuration are subject to the project's plan/runtime limits; confirm the deployment log before changing production aliases.

From Windows Command Prompt, in the backend folder:

```bat
  cd /d "<project-folder>\backend"
npx vercel@69.1.0 --prod
```

Do not paste environment values into chat or the command line. Keep `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `APP_CORS_ALLOWED_ORIGINS`, and other secrets in the Vercel project environment settings. Vercel redeployment is a manual action and is not performed here.

## Existing EC2 target (prepared, not applied)

The intended layout is the existing Amazon Linux 2023 EC2 instance with Nginx serving static frontend files and proxying `/api/` to Spring Boot on loopback. TiDB Cloud remains the database and must be reached with TLS. Keep inbound 3306 and 8080 closed; retain HTTPS and restricted SSH until Session Manager is tested. The earlier EC2 Nginx root served the stock welcome page, so confirm the intended static files before switching traffic.

Before deploying any JAR or frontend files:

1. Verify which host/database is authoritative and confirm a restorable database backup.
2. Record a read-only copy of the current Nginx and systemd configuration.
3. Confirm `APP_CORS_ALLOWED_ORIGINS` contains only the actual frontend origin.
4. Store database configuration outside the repository with root-readable permissions.
5. Build/test the artifact and verify its SHA-256 locally; transfer it only after approval.
6. Back up the currently served files/configuration, validate Nginx before reload, and keep a tested rollback command.
7. Check local and external `/api/health`, TLS certificate validity, registration/login, and API/browser behavior.

No production upload, service restart, Nginx change, DNS change, or AWS control-plane action was performed by this task.

## Infrastructure checks

`terraform/` contains optional AWS integrations only; it does not manage or replace the existing EC2 host. Defaults are disabled. Do not apply until the manual inventory, estimate, plan review, and approval are complete. See [AWS_MANUAL_ACTIONS.md](AWS_MANUAL_ACTIONS.md).
