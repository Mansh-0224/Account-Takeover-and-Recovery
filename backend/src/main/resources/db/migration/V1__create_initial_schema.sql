-- Initial schema for a fresh MySQL 8 / compatible MariaDB database.
-- Existing databases must be inspected and explicitly baselined at version 1;
-- do not run this script manually against an existing schema.

CREATE TABLE tenants (
    id          VARCHAR(36)  NOT NULL,
    name        VARCHAR(120) NOT NULL,
    slug        VARCHAR(60)  NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    created_at  DATETIME(6) NULL,
    CONSTRAINT pk_tenants PRIMARY KEY (id),
    CONSTRAINT uq_tenants_slug UNIQUE (slug)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE roles (
    name        VARCHAR(30)  NOT NULL,
    description VARCHAR(200) NULL,
    CONSTRAINT pk_roles PRIMARY KEY (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE users (
    id                  VARCHAR(36)  NOT NULL,
    tenant_id           VARCHAR(36)  NOT NULL,
    email               VARCHAR(255) NOT NULL,
    password_hash       VARCHAR(100) NOT NULL,
    full_name           VARCHAR(120) NULL,
    role_name           VARCHAR(30)  NOT NULL,
    status              VARCHAR(30)  NOT NULL,
    failed_login_count  INT          NOT NULL,
    last_failed_login_at DATETIME(6) NULL,
    password_changed_at DATETIME(6) NULL,
    created_at          DATETIME(6) NULL,
    updated_at          DATETIME(6) NULL,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uq_users_email UNIQUE (email),
    INDEX ix_users_tenant_id (tenant_id),
    INDEX ix_users_role_name (role_name),
    CONSTRAINT fk_users_tenant FOREIGN KEY (tenant_id) REFERENCES tenants (id),
    CONSTRAINT fk_users_role FOREIGN KEY (role_name) REFERENCES roles (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE sessions (
    id          VARCHAR(36)  NOT NULL,
    user_id     VARCHAR(36)  NOT NULL,
    tenant_id   VARCHAR(36)  NOT NULL,
    token_hash  VARCHAR(64)  NOT NULL,
    device_id   VARCHAR(100) NULL,
    ip_address  VARCHAR(45)  NULL,
    location    VARCHAR(100) NULL,
    user_agent  VARCHAR(300) NULL,
    created_at  DATETIME(6) NULL,
    last_seen   DATETIME(6) NULL,
    expires_at  DATETIME(6) NOT NULL,
    status      VARCHAR(10)  NOT NULL,
    revoked_at  DATETIME(6) NULL,
    CONSTRAINT pk_sessions PRIMARY KEY (id),
    CONSTRAINT uq_sessions_token_hash UNIQUE (token_hash),
    INDEX ix_sessions_user_id (user_id),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE recovery_requests (
    id              VARCHAR(36) NOT NULL,
    user_id         VARCHAR(36) NOT NULL,
    tenant_id       VARCHAR(36) NOT NULL,
    status          VARCHAR(10) NOT NULL,
    code_hash       VARCHAR(64) NOT NULL,
    expires_at      DATETIME(6) NOT NULL,
    attempt_counter INT         NOT NULL,
    created_at      DATETIME(6) NULL,
    verified_at     DATETIME(6) NULL,
    completed_at    DATETIME(6) NULL,
    CONSTRAINT pk_recovery_requests PRIMARY KEY (id),
    INDEX ix_recovery_requests_user_id (user_id),
    CONSTRAINT fk_recovery_requests_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE incidents (
    id          VARCHAR(36)  NOT NULL,
    tenant_id   VARCHAR(36)  NOT NULL,
    user_id     VARCHAR(36)  NOT NULL,
    type        VARCHAR(20)  NOT NULL,
    severity    VARCHAR(10)  NOT NULL,
    risk_score  INT          NOT NULL,
    status      VARCHAR(20)  NOT NULL,
    created_at  DATETIME(6) NULL,
    resolved_at DATETIME(6) NULL,
    description VARCHAR(500) NULL,
    CONSTRAINT pk_incidents PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE risk_assessments (
    id                       VARCHAR(36)  NOT NULL,
    tenant_id                VARCHAR(36)  NOT NULL,
    user_id                  VARCHAR(36)  NOT NULL,
    score                    INT          NOT NULL,
    behavioral_anomaly_score INT          NOT NULL DEFAULT 0,
    rule_based_score         INT          NOT NULL DEFAULT 0,
    behavioral_deviation_score INT        NOT NULL DEFAULT 0,
    risk_category            VARCHAR(32)  NULL,
    evidence_quality         VARCHAR(16)  NULL,
    model_version            VARCHAR(64)  NULL,
    explanation              TEXT         NULL,
    recommended_action       VARCHAR(300) NULL,
    behavioral_model_ready   BOOLEAN      NOT NULL DEFAULT FALSE,
    risk_level               VARCHAR(10)  NOT NULL,
    signals                  VARCHAR(300) NULL,
    trigger_type             VARCHAR(20)  NOT NULL,
    decision                 VARCHAR(10)  NOT NULL,
    created_at               DATETIME(6) NULL,
    CONSTRAINT pk_risk_assessments PRIMARY KEY (id),
    INDEX idx_risk_assessments_tenant_user_created (tenant_id, user_id, created_at),
    INDEX idx_risk_assessments_tenant_created (tenant_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE security_events (
    id          VARCHAR(36)  NOT NULL,
    tenant_id   VARCHAR(36)  NULL,
    user_id     VARCHAR(36)  NULL,
    event_type  VARCHAR(30)  NOT NULL,
    timestamp   DATETIME(6) NOT NULL,
    ip_address  VARCHAR(45)  NULL,
    device      VARCHAR(300) NULL,
    severity    VARCHAR(10)  NOT NULL,
    description VARCHAR(500) NULL,
    CONSTRAINT pk_security_events PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
