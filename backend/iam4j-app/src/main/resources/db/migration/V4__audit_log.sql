-- framework4j-audit JdbcAuditSink — append-only 审计日志表
-- V4 — iami_membership_audit_log 已存在（V3），本表为 framework4j 框架级 @Auditable
CREATE TABLE IF NOT EXISTS audit_log (
    id              BIGSERIAL       PRIMARY KEY,
    action          VARCHAR(64)     NOT NULL,
    target_type     VARCHAR(64)     NOT NULL,
    target_id       VARCHAR(64),
    actor           VARCHAR(64),
    result          VARCHAR(16)     NOT NULL,
    error_message   TEXT,
    args_json       TEXT,
    result_json     TEXT,
    ip              VARCHAR(45),
    user_agent      VARCHAR(255),
    trace_id        VARCHAR(64),
    "timestamp"     TIMESTAMPTZ     NOT NULL,
    prev_hash       VARCHAR(128)    NOT NULL,
    hash            VARCHAR(128)    NOT NULL UNIQUE
);
CREATE INDEX IF NOT EXISTS idx_audit_target ON audit_log (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_audit_actor_time ON audit_log (actor, "timestamp" DESC);
CREATE INDEX IF NOT EXISTS idx_audit_time ON audit_log ("timestamp" DESC);
