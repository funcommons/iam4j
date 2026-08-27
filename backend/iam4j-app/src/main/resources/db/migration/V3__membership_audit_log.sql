-- ============================================================================
-- V3 — 成员关系审计日志表（MEMB-015 + 所有写操作审计）
-- ============================================================================

CREATE TABLE iami_membership_audit_log (
    id              BIGSERIAL       PRIMARY KEY,
    membership_id   BIGINT          NOT NULL,
    account_id      BIGINT          NOT NULL,
    user_id         BIGINT          NOT NULL,
    action          VARCHAR(30)     NOT NULL,
    before_value    JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value     JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id     BIGINT          NOT NULL,
    reason          VARCHAR(255)    NOT NULL DEFAULT '',
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_membership_audit_action
        CHECK (action IN ('INVITE','ACCEPT','REJECT','SUSPEND','RESUME','REMOVE','LEAVE','ROLE_CHANGE'))
);

CREATE INDEX idx_membership_audit_account ON iami_membership_audit_log (account_id, created_at);
CREATE INDEX idx_membership_audit_user ON iami_membership_audit_log (user_id, created_at);
CREATE INDEX idx_membership_audit_membership ON iami_membership_audit_log (membership_id, created_at);

COMMENT ON TABLE iami_membership_audit_log IS '成员关系变更审计表';
COMMENT ON COLUMN iami_membership_audit_log.action IS 'INVITE邀请 ACCEPT接受 REJECT拒绝 SUSPEND暂停 RESUME恢复 REMOVE移除 LEAVE主动退出 ROLE_CHANGE改角色';
