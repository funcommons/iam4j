-- V9 — 事件外发（P1-1 Outbox 最小方案）
-- 事务性发件箱：域服务在同一事务内写 PENDING 事件，投递器（/v1/admin/outbox/dispatch，
-- 部署侧 crontab 驱动）按订阅者 HMAC 签名外发；重试退避，超限 DEAD。

CREATE TABLE IF NOT EXISTS iami_event_outbox (
    id              BIGSERIAL       PRIMARY KEY,
    event_type      VARCHAR(64)     NOT NULL,
    aggregate_type  VARCHAR(32)     NOT NULL,
    aggregate_id    VARCHAR(64)     NOT NULL,
    payload         JSONB           NOT NULL,
    status          VARCHAR(16)     NOT NULL DEFAULT 'PENDING',
    retry_count     INT             NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error      TEXT,
    created_at      TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_at    TIMESTAMPTZ,

    CONSTRAINT ck_outbox_status CHECK (status IN ('PENDING', 'DELIVERED', 'DEAD'))
);

-- 投递扫描只看 PENDING 且到期（部分索引，量级增长后依旧窄）
CREATE INDEX IF NOT EXISTS idx_outbox_due
    ON iami_event_outbox (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_outbox_aggregate
    ON iami_event_outbox (aggregate_type, aggregate_id, created_at);

CREATE TABLE IF NOT EXISTS iami_webhook_subscriber (
    id          BIGSERIAL       PRIMARY KEY,
    name        VARCHAR(64)     NOT NULL,
    url         VARCHAR(500)    NOT NULL,
    secret      VARCHAR(255)    NOT NULL,
    events      VARCHAR(500)    NOT NULL DEFAULT '*',
    is_active   BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE iami_event_outbox IS '事务性发件箱（事件外发 P1-1）：与业务同事务写 PENDING，投递器签名外发';
COMMENT ON COLUMN iami_webhook_subscriber.secret IS 'HMAC-SHA256 密钥（X-Iam-Signature = HMAC(timestamp + "." + body)）';
