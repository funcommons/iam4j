-- V7 — 控制台操作员凭证表
-- 背景：原实现只有单个共享 operator-key + 客户端登录时自报 roles（uid 恒为 0，
-- 审计无法归因到具体人）。本表把操作员升级为一等实体：
--   * 一人一凭证（只存 SHA-256，不落明文），支持停用/轮换；
--   * 角色集由服务端固定，登录请求不再接受客户端自报；
--   * uid claim 写入真实 operator.id → OperatorContext / @Auditable /
--     iami_membership_audit_log / iami_platform_audit_log 自动归因。
CREATE TABLE IF NOT EXISTS iami_operator (
    id            BIGSERIAL      PRIMARY KEY,
    name          VARCHAR(64)    NOT NULL,
    key_hash      CHAR(64)       NOT NULL UNIQUE,
    roles         VARCHAR(255)   NOT NULL DEFAULT 'PLATFORM_ADMIN',
    status        VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_operator_status CHECK (status IN ('ACTIVE', 'DISABLED'))
);

COMMENT ON TABLE iami_operator IS '控制台操作员凭证表（roles 为服务端固定角色集 CSV）';
