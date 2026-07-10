-- ============================================================================
-- iam4j-identity 数据库初始化脚本
-- 数据库: PostgreSQL 16+
-- 字符集: UTF8
-- 命名规范: mc-database-spec v1.2
-- 版本: 1.0.0
-- 创建日期: 2026-07-09
-- ============================================================================

-- 启用必要扩展
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
-- CREATE EXTENSION IF NOT EXISTS "pgcrypto";  -- 如需数据库内加密

-- 设置时区
SET timezone = 'Asia/Shanghai';

-- ============================================================================
-- 一、用户域 (5 张表)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1.1 iami_user - 用户基础表
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user (
    id                  BIGINT          PRIMARY KEY,
    nickname            VARCHAR(30)     NOT NULL,
    avatar_url          VARCHAR(255)    NOT NULL DEFAULT '',
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    default_account_id  BIGINT          NOT NULL DEFAULT 0,
    attributes          JSONB           NOT NULL DEFAULT '{}'::jsonb,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT ck_user_status CHECK (status IN ('ACTIVE', 'FROZEN', 'CANCELLED'))
);

CREATE INDEX idx_user_status ON iami_user (status, is_deleted);
CREATE INDEX idx_user_created ON iami_user (created_at);
CREATE INDEX idx_user_attributes ON iami_user USING GIN (attributes);
COMMENT ON TABLE iami_user IS '用户基础表';
COMMENT ON COLUMN iami_user.id IS '雪花ID';
COMMENT ON COLUMN iami_user.status IS 'ACTIVE=正常 FROZEN=冻结 CANCELLED=注销';
COMMENT ON COLUMN iami_user.default_account_id IS '默认账户ID';
COMMENT ON COLUMN iami_user.attributes IS '动态属性JSONB';

-- ----------------------------------------------------------------------------
-- 1.2 iami_user_phone - 用户绑定手机
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_phone (
    id                  BIGINT          PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    phone_hash          CHAR(64)        NOT NULL,
    phone_encrypted     BYTEA           NOT NULL,
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE
);

CREATE UNIQUE INDEX uk_user_phone_primary
    ON iami_user_phone (user_id)
    WHERE is_primary = TRUE AND is_deleted = FALSE;

CREATE INDEX idx_phone_user ON iami_user_phone (user_id, is_deleted);
CREATE INDEX idx_phone_hash ON iami_user_phone (phone_hash);
COMMENT ON TABLE iami_user_phone IS '用户绑定手机表';
COMMENT ON COLUMN iami_user_phone.phone_hash IS 'SHA-256哈希用于查询';
COMMENT ON COLUMN iami_user_phone.phone_encrypted IS 'AES-256-GCM加密密文';

-- ----------------------------------------------------------------------------
-- 1.3 iami_user_email - 用户绑定邮箱
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_email (
    id                  BIGINT          PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    email               VARCHAR(255)    NOT NULL,
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT ck_email_format CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$')
);

CREATE UNIQUE INDEX uk_user_email_active
    ON iami_user_email (email)
    WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uk_user_email_primary
    ON iami_user_email (user_id)
    WHERE is_primary = TRUE AND is_deleted = FALSE;

CREATE INDEX idx_email_user ON iami_user_email (user_id, is_deleted);
COMMENT ON TABLE iami_user_email IS '用户绑定邮箱表';

-- ----------------------------------------------------------------------------
-- 1.4 iami_user_third_party_bind - 用户三方平台绑定
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_third_party_bind (
    id                      BIGINT          PRIMARY KEY,
    user_id                 BIGINT          NOT NULL,
    platform_id             BIGINT          NOT NULL,
    third_party_uid         VARCHAR(255)    NOT NULL,
    third_party_unionid     VARCHAR(255)    NOT NULL DEFAULT '',
    nickname                VARCHAR(255)    NOT NULL DEFAULT '',
    avatar_url              VARCHAR(255)    NOT NULL DEFAULT '',
    extra                   JSONB           NOT NULL DEFAULT '{}'::jsonb,
    bound_at                TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    unbound_at              TIMESTAMPTZ,
    is_deleted              BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT uk_user_platform UNIQUE (user_id, platform_id, third_party_uid, is_deleted)
);

CREATE INDEX idx_bind_user ON iami_user_third_party_bind (user_id, is_deleted);
CREATE INDEX idx_bind_platform ON iami_user_third_party_bind (platform_id, is_deleted);
CREATE INDEX idx_bind_uid ON iami_user_third_party_bind (third_party_uid, platform_id);
CREATE INDEX idx_bind_extra ON iami_user_third_party_bind USING GIN (extra);
COMMENT ON TABLE iami_user_third_party_bind IS '用户三方平台绑定表';
COMMENT ON COLUMN iami_user_third_party_bind.platform_id IS 'FK→iami_platform.id';

-- ----------------------------------------------------------------------------
-- 1.5 iami_user_real_name - 用户实名
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_real_name (
    user_id             BIGINT          PRIMARY KEY,
    real_name           VARCHAR(50)     NOT NULL,
    id_type             VARCHAR(20)     NOT NULL DEFAULT 'ID_CARD',
    id_no_hash          CHAR(64)        NOT NULL,
    id_no_encrypted     BYTEA           NOT NULL,
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_id_type CHECK (id_type IN ('ID_CARD', 'PASSPORT'))
);

CREATE UNIQUE INDEX uk_id_no_hash ON iami_user_real_name (id_no_hash);
COMMENT ON TABLE iami_user_real_name IS '用户实名表（1:1扩展）';
COMMENT ON COLUMN iami_user_real_name.user_id IS 'PK=FK→iami_user.id';

-- ============================================================================
-- 二、账户域 (6 张表)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 2.1 iami_account - 账户基础表
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account (
    id                  BIGINT          PRIMARY KEY,
    name                VARCHAR(100)    NOT NULL,
    type                VARCHAR(20)     NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',
    attributes          JSONB           NOT NULL DEFAULT '{}'::jsonb,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT ck_account_type CHECK (type IN ('PERSONAL', 'ENTERPRISE')),
    CONSTRAINT ck_account_status CHECK (status IN ('ACTIVE', 'FROZEN', 'CANCELLED'))
);

CREATE INDEX idx_account_type_status ON iami_account (type, status, is_deleted);
CREATE INDEX idx_account_name ON iami_account (name, is_deleted);
CREATE INDEX idx_account_attributes ON iami_account USING GIN (attributes);
COMMENT ON TABLE iami_account IS '账户基础表（权益主体）';
COMMENT ON COLUMN iami_account.type IS 'PERSONAL=个人 ENTERPRISE=企业';
COMMENT ON COLUMN iami_account.status IS 'ACTIVE=正常 FROZEN=冻结 CANCELLED=注销';

-- ----------------------------------------------------------------------------
-- 2.2 iami_account_address - 账户收件地址
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_address (
    id                  BIGINT          PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    province            VARCHAR(50)     NOT NULL DEFAULT '',
    city                VARCHAR(50)     NOT NULL DEFAULT '',
    district            VARCHAR(50)     NOT NULL DEFAULT '',
    street              VARCHAR(100)    NOT NULL DEFAULT '',
    detail              VARCHAR(255)    NOT NULL DEFAULT '',
    postal_code         VARCHAR(20)     NOT NULL DEFAULT '',
    coordinate          VARCHAR(50)     NOT NULL DEFAULT '',
    recipient           VARCHAR(50)     NOT NULL,
    contact_phone       VARCHAR(50)     NOT NULL DEFAULT '',
    is_default          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_address_account ON iami_account_address (account_id, is_deleted);
CREATE UNIQUE INDEX uk_address_default
    ON iami_account_address (account_id)
    WHERE is_default = TRUE AND is_deleted = FALSE;
COMMENT ON TABLE iami_account_address IS '账户收件地址表';

-- ----------------------------------------------------------------------------
-- 2.3 iami_account_tag_dict - 账户标签字典
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_tag_dict (
    id                  SERIAL          PRIMARY KEY,
    category            VARCHAR(50)     NOT NULL,
    tag_value           VARCHAR(100)    NOT NULL,
    label               VARCHAR(100)    NOT NULL DEFAULT '',
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_account_tag_dict UNIQUE (category, tag_value)
);

CREATE INDEX idx_account_tag_dict_category ON iami_account_tag_dict (category, sort_order);
COMMENT ON TABLE iami_account_tag_dict IS '账户标签字典表';
COMMENT ON COLUMN iami_account_tag_dict.id IS 'SERIAL int4';

-- ----------------------------------------------------------------------------
-- 2.4 iami_account_tag - 账户标签关系
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    tag_id              INT             NOT NULL,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_account_tag UNIQUE (account_id, tag_id)
);

CREATE INDEX idx_account_tag_account ON iami_account_tag (account_id);
CREATE INDEX idx_account_tag_tag ON iami_account_tag (tag_id);
COMMENT ON TABLE iami_account_tag IS '账户标签关系表';
COMMENT ON COLUMN iami_account_tag.tag_id IS 'FK→iami_account_tag_dict.id';

-- ----------------------------------------------------------------------------
-- 2.5 iami_enterprise_attr - 企业属性
-- ----------------------------------------------------------------------------
CREATE TABLE iami_enterprise_attr (
    account_id          BIGINT          PRIMARY KEY,
    name                VARCHAR(100)    NOT NULL,
    industry            VARCHAR(50)     NOT NULL DEFAULT '',
    province            VARCHAR(50)     NOT NULL DEFAULT '',
    city                VARCHAR(50)     NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_enterprise_industry ON iami_enterprise_attr (industry);
CREATE INDEX idx_enterprise_region ON iami_enterprise_attr (province, city);
COMMENT ON TABLE iami_enterprise_attr IS '企业属性表（1:1扩展）';
COMMENT ON COLUMN iami_enterprise_attr.account_id IS 'PK=FK→iami_account.id';

-- ----------------------------------------------------------------------------
-- 2.6 iami_account_real_name - 账户实名（版本化）
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_real_name (
    account_id              BIGINT          NOT NULL,
    version                 INT             NOT NULL DEFAULT 1,
    legal_person_user_id    BIGINT          NOT NULL,
    credit_no_hash          CHAR(64)        NOT NULL,
    credit_no_encrypted     BYTEA           NOT NULL,
    full_name               VARCHAR(100)    NOT NULL,
    business_scope          TEXT            NOT NULL DEFAULT '',
    verified_at             TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_current              BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    PRIMARY KEY (account_id, version)
);

CREATE UNIQUE INDEX uk_account_real_name_current
    ON iami_account_real_name (account_id)
    WHERE is_current = TRUE;

CREATE UNIQUE INDEX uk_credit_no_current
    ON iami_account_real_name (credit_no_hash)
    WHERE is_current = TRUE;

CREATE INDEX idx_account_real_name_user
    ON iami_account_real_name (account_id, is_current)
    WHERE is_current = TRUE;
COMMENT ON TABLE iami_account_real_name IS '账户实名表（版本化）';
COMMENT ON COLUMN iami_account_real_name.verified_at IS '首次实名时间（不可变）';
COMMENT ON COLUMN iami_account_real_name.is_current IS '是否当前生效版本';

-- ============================================================================
-- 三、成员关系域 (4 张表)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 3.1 iami_account_role - 账户角色
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_role (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL DEFAULT 0,
    name                VARCHAR(50)     NOT NULL,
    display_name        VARCHAR(50)     NOT NULL DEFAULT '',
    is_system           BOOLEAN         NOT NULL DEFAULT FALSE,
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT uk_role UNIQUE (account_id, name, is_deleted)
);

CREATE INDEX idx_role_account ON iami_account_role (account_id, is_deleted);
CREATE INDEX idx_role_system ON iami_account_role (name) WHERE is_system = TRUE;
COMMENT ON TABLE iami_account_role IS '账户角色表';
COMMENT ON COLUMN iami_account_role.account_id IS '0=系统角色 否则=账户自定义';
COMMENT ON COLUMN iami_account_role.is_system IS '是否系统内置';

-- ----------------------------------------------------------------------------
-- 3.2 iami_membership - 成员关系
-- ----------------------------------------------------------------------------
CREATE TABLE iami_membership (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    user_id             BIGINT          NOT NULL,
    role_id             BIGINT          NOT NULL,
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    invited_by          BIGINT          NOT NULL DEFAULT 0,
    remark              VARCHAR(255)    NOT NULL DEFAULT '',
    joined_at           TIMESTAMPTZ,
    left_at             TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT ck_membership_status
        CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REMOVED', 'REJECTED'))
);

CREATE UNIQUE INDEX uk_membership_active
    ON iami_membership (account_id, user_id, role_id)
    WHERE status = 'ACTIVE' AND is_deleted = FALSE;

CREATE INDEX idx_membership_user ON iami_membership (user_id, status, is_deleted);
CREATE INDEX idx_membership_account ON iami_membership (account_id, status, is_deleted);
CREATE INDEX idx_membership_role ON iami_membership (role_id);
COMMENT ON TABLE iami_membership IS '成员关系表';
COMMENT ON COLUMN iami_membership.status IS 'PENDING/ACTIVE/SUSPENDED/REMOVED/REJECTED';

-- ----------------------------------------------------------------------------
-- 3.3 iami_membership_tag_dict - 成员标签字典
-- ----------------------------------------------------------------------------
CREATE TABLE iami_membership_tag_dict (
    id                  SERIAL          PRIMARY KEY,
    category            VARCHAR(50)     NOT NULL,
    tag_value           VARCHAR(100)    NOT NULL,
    label               VARCHAR(100)    NOT NULL DEFAULT '',
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_membership_tag_dict UNIQUE (category, tag_value)
);
COMMENT ON TABLE iami_membership_tag_dict IS '成员标签字典表';

-- ----------------------------------------------------------------------------
-- 3.4 iami_membership_tag - 成员标签关系
-- ----------------------------------------------------------------------------
CREATE TABLE iami_membership_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    membership_id       BIGINT          NOT NULL,
    tag_id              INT             NOT NULL,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_membership_tag UNIQUE (membership_id, tag_id)
);

CREATE INDEX idx_membership_tag_membership ON iami_membership_tag (membership_id);
COMMENT ON TABLE iami_membership_tag IS '成员标签关系表';

-- ============================================================================
-- 四、用户标签与平台 (3 张表)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 4.1 iami_user_tag_dict - 用户标签字典
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_tag_dict (
    id                  SERIAL          PRIMARY KEY,
    category            VARCHAR(50)     NOT NULL,
    tag_value           VARCHAR(100)    NOT NULL,
    label               VARCHAR(100)    NOT NULL DEFAULT '',
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_user_tag_dict UNIQUE (category, tag_value)
);
COMMENT ON TABLE iami_user_tag_dict IS '用户标签字典表';

-- ----------------------------------------------------------------------------
-- 4.2 iami_user_tag - 用户标签关系
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    tag_id              INT             NOT NULL,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_user_tag UNIQUE (user_id, tag_id)
);

CREATE INDEX idx_user_tag_user ON iami_user_tag (user_id);
COMMENT ON TABLE iami_user_tag IS '用户标签关系表';

-- ----------------------------------------------------------------------------
-- 4.3 iami_platform - 三方平台字典
-- ----------------------------------------------------------------------------
CREATE TABLE iami_platform (
    id                  BIGSERIAL       PRIMARY KEY,
    platform_type       VARCHAR(50)     NOT NULL,
    platform_name       VARCHAR(100)    NOT NULL,
    icon_url            VARCHAR(255)    NOT NULL DEFAULT '',
    bind_count_limit    INT             NOT NULL DEFAULT 1,
    sort_order          INT             NOT NULL DEFAULT 0,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    platform_ext        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    remark              VARCHAR(255)    NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by          BIGINT          NOT NULL DEFAULT 0,
    updated_by          BIGINT          NOT NULL DEFAULT 0,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,

    CONSTRAINT uk_platform_type UNIQUE (platform_type, is_deleted)
);

CREATE INDEX idx_platform_active ON iami_platform (is_active, is_deleted, sort_order);
CREATE INDEX idx_platform_ext ON iami_platform USING GIN (platform_ext);
COMMENT ON TABLE iami_platform IS '三方平台字典表';
COMMENT ON COLUMN iami_platform.platform_ext IS 'OAuth配置透传字段（认证服务可用可不用）';

-- ============================================================================
-- 五、日志与变更 (5 张表)
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 5.1 iami_user_real_name_log - 用户实名记录
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_real_name_log (
    id                  BIGSERIAL       PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    process_data        JSONB           NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX idx_user_real_name_log_user ON iami_user_real_name_log (user_id, verified_at);
CREATE INDEX idx_user_real_name_log_data ON iami_user_real_name_log USING GIN (process_data);
COMMENT ON TABLE iami_user_real_name_log IS '用户实名记录表';
COMMENT ON COLUMN iami_user_real_name_log.process_data IS '脱敏过程数据';

-- ----------------------------------------------------------------------------
-- 5.2 iami_account_real_name_log - 账户实名记录
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_real_name_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    version             INT             NOT NULL,
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    process_data        JSONB           NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX idx_account_real_name_log_account
    ON iami_account_real_name_log (account_id, version, verified_at);
COMMENT ON TABLE iami_account_real_name_log IS '账户实名记录表';

-- ----------------------------------------------------------------------------
-- 5.3 iami_account_change_log - 账户变更记录
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_change_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    change_type         VARCHAR(50)     NOT NULL,
    before_value        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value         JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id         BIGINT          NOT NULL DEFAULT 0,
    reason              VARCHAR(255)    NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_account_change_type
        CHECK (change_type IN ('TYPE_UPGRADE', 'NAME_CHANGE', 'STATUS_CHANGE', 'OTHER'))
);

CREATE INDEX idx_account_change_account ON iami_account_change_log (account_id, created_at);
CREATE INDEX idx_account_change_type ON iami_account_change_log (change_type, created_at);
COMMENT ON TABLE iami_account_change_log IS '账户变更记录表';
COMMENT ON COLUMN iami_account_change_log.change_type IS 'TYPE_UPGRADE升级 NAME_CHANGE改名 STATUS_CHANGE状态变更';

-- ----------------------------------------------------------------------------
-- 5.4 iami_account_real_name_change_log - 账户实名变更历史
-- ----------------------------------------------------------------------------
CREATE TABLE iami_account_real_name_change_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    change_type         VARCHAR(50)     NOT NULL,
    before_value        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value         JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id         BIGINT          NOT NULL,
    approver_id         BIGINT          NOT NULL DEFAULT 0,
    approval_status     VARCHAR(20)     NOT NULL DEFAULT 'PENDING',
    approval_at         TIMESTAMPTZ,
    reason              VARCHAR(255)    NOT NULL DEFAULT '',
    attachments         JSONB           NOT NULL DEFAULT '[]'::jsonb,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_change_type
        CHECK (change_type IN ('LEGAL_PERSON', 'FULL_NAME', 'CREDIT_NO', 'BUSINESS_SCOPE')),
    CONSTRAINT ck_approval_status
        CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED'))
);

CREATE INDEX idx_account_real_name_change_account
    ON iami_account_real_name_change_log (account_id, created_at);
COMMENT ON TABLE iami_account_real_name_change_log IS '账户实名变更历史表';

-- ----------------------------------------------------------------------------
-- 5.5 iami_platform_audit_log - 平台变更审计
-- ----------------------------------------------------------------------------
CREATE TABLE iami_platform_audit_log (
    id                  BIGSERIAL       PRIMARY KEY,
    platform_id         BIGINT          NOT NULL,
    action              VARCHAR(50)     NOT NULL,
    before_value        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value         JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id         BIGINT          NOT NULL,
    operator_ip         VARCHAR(50)     NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_platform_action
        CHECK (action IN ('CREATE', 'UPDATE', 'ACTIVATE', 'DEACTIVATE', 'DELETE'))
);

CREATE INDEX idx_platform_audit_platform ON iami_platform_audit_log (platform_id, created_at);
COMMENT ON TABLE iami_platform_audit_log IS '平台变更审计表';

-- ============================================================================
-- 六、初始化数据 (可选)
-- ============================================================================

-- 初始化系统角色（account_id=0 表示系统角色）
INSERT INTO iami_account_role (account_id, name, display_name, is_system, sort_order) VALUES
    (0, 'owner',         '所有者',  TRUE, 1),
    (0, 'legal_person',  '法人',    TRUE, 2),
    (0, 'member',        '成员',    TRUE, 3),
    (0, 'sales',         '销售',    TRUE, 4),
    (0, 'finance',       '财务',    TRUE, 5),
    (0, 'hr',            '人事',    TRUE, 6),
    (0, 'support',       '客服',    TRUE, 7);

-- ============================================================================
-- 七、P0 业务增强 - 用户合并记录表
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 7.1 iami_user_merge_log - 用户合并记录
-- ----------------------------------------------------------------------------
CREATE TABLE iami_user_merge_log (
    id                  BIGSERIAL       PRIMARY KEY,
    source_user_id      BIGINT          NOT NULL,
    target_user_id      BIGINT          NOT NULL,
    conflict_strategy   VARCHAR(20)     NOT NULL DEFAULT 'SKIP',
    merged_phones       INT             NOT NULL DEFAULT 0,
    merged_emails       INT             NOT NULL DEFAULT 0,
    merged_binds        INT             NOT NULL DEFAULT 0,
    merged_memberships  INT             NOT NULL DEFAULT 0,
    skipped_conflicts   JSONB           NOT NULL DEFAULT '[]'::jsonb,
    reason              VARCHAR(255)    NOT NULL DEFAULT '',
    operator_id         BIGINT          NOT NULL,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_merge_source ON iami_user_merge_log (source_user_id);
CREATE INDEX idx_user_merge_target ON iami_user_merge_log (target_user_id);
CREATE INDEX idx_user_merge_created ON iami_user_merge_log (created_at);
COMMENT ON TABLE iami_user_merge_log IS '用户合并记录表';
COMMENT ON COLUMN iami_user_merge_log.source_user_id IS '被合并用户（吸收后CANCELLED）';
COMMENT ON COLUMN iami_user_merge_log.target_user_id IS '合并目标用户（保留）';

-- ============================================================================
-- 脚本结束
-- 共创建 24 张表 + 1 张角色初始数据
-- ============================================================================
