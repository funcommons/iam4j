-- V8 — 平台接入凭证（P1-3：平台从"名称+状态"升级为完整接入实体）
-- 对齐阿里云 IDaaS / Okta Application 模型：
--   * access_key + secret（secret 只存 SHA-256，明文仅签发/轮换响应返回一次）
--   * scopes 白名单（CSV，运行时校验的授权数据源）
--   * callback_domains 白名单（embed-token / OAuth 回调 Origin 校验数据源）
--   * 一平台同时至多一张 ACTIVE 凭证（部分唯一索引），轮换留 rotated_from_id 链
CREATE TABLE IF NOT EXISTS iami_platform_credential (
    id               BIGSERIAL      PRIMARY KEY,
    platform_id      BIGINT         NOT NULL,
    access_key       VARCHAR(32)    NOT NULL UNIQUE,
    secret_hash      CHAR(64)       NOT NULL,
    scopes           VARCHAR(255)   NOT NULL DEFAULT 'read',
    callback_domains VARCHAR(500)   NOT NULL DEFAULT '',
    status           VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    rotated_from_id  BIGINT,
    last_rotated_at  TIMESTAMPTZ,
    created_by       BIGINT         NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_plat_cred_status CHECK (status IN ('ACTIVE', 'REVOKED'))
);

-- 一平台同时仅一张 ACTIVE 凭证（轮换 = 旧行 REVOKED + 新行 ACTIVE）
CREATE UNIQUE INDEX IF NOT EXISTS uk_plat_cred_one_active
    ON iami_platform_credential (platform_id) WHERE status = 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_plat_cred_platform
    ON iami_platform_credential (platform_id, created_at);

COMMENT ON TABLE iami_platform_credential IS '平台接入凭证（scopes/callback_domains 为白名单数据源，明文 secret 仅签发时返回一次）';
