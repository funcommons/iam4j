# iam4j-identity 数据库设计

> **数据库**：PostgreSQL 16+（推荐）
> **命名规范**：遵循 `mc-database-spec` v1.2
> **表前缀**：`iami_`（统一）
> **核心模块**：用户/账户/成员关系（identity）
> **关联文档**：`iam4j-identity-业务设计.md`、`iam4j项目技术方案-技术栈.md`

---

## 一、设计原则

### 1.1 全局铁律（遵循 mc-database-spec）

| # | 规则 | 说明 |
|---|------|------|
| 1 | 表必须有主键 `id` | bigint 雪花 ID（实体表）/ bigserial（关系表） |
| 2 | 所有表必备 `created_at` | timestamptz，默认 `CURRENT_TIMESTAMP` |
| 3 | 禁止 `SELECT *` | 明确列出字段 |
| 4 | 禁止外键约束 | 数据一致性在应用层保证 |
| 5 | 字段尽量 NOT NULL + DEFAULT | 避免 NULL 影响索引和 count |
| 6 | JSONB 必带 GIN 索引 | `USING GIN (jsonb_col)` |
| 7 | 金额用 `numeric(M,D)` | 本系统暂不涉及 |
| 8 | 标签系统用 `int[]` + intarray | 本系统标签用 JSONB（暂不引入 intarray 复杂度） |

### 1.2 表类型与命名

| 性质 | 类型 | 后缀 | 本系统示例 |
|------|------|------|-----------|
| 核心业务对象 | 实体表 | 无 | `iami_user`、`iami_account` |
| 多对多映射 | 关系表 | `_rel` | `iami_membership`（关系表但已用业务名） |
| 主实体冷数据 | 扩展表 | `_profile` | `iami_account_address` |
| 动态键值对 | 扩展表 EAV | `attributes JSONB` | `iami_user.attributes` |
| 静态配置/字典 | 配置/字典表 | `_dict` | `iami_platform_dict` |
| 操作日志/历史 | 日志表 | `_log` | `iami_account_change_log` |

**命名规则**：
- 表名：snake_case，小写+下划线
- 字段名：snake_case，≤ 32 字符
- 状态/类型字段：`varchar` + 大写英文值（`ACTIVE`/`FROZEN`/`PENDING`）
- 禁 `ENUM` 类型（用 `varchar` + `CHECK` 约束）

### 1.3 表清单（按域）

#### 用户域（5 张）
- `iami_user` - 用户基础表
- `iami_user_phone` - 用户绑定手机
- `iami_user_email` - 用户绑定邮箱
- `iami_user_third_party_bind` - 用户绑定三方平台
- `iami_user_real_name` - 用户实名

#### 账户域（6 张）
- `iami_account` - 账户基础表
- `iami_account_address` - 账户收件地址
- `iami_account_tag_dict` - 账户标签字典
- `iami_account_tag` - 账户标签关系
- `iami_enterprise_attr` - 企业属性（1:1 扩展）
- `iami_account_real_name` - 账户实名

#### 成员关系域（4 张）
- `iami_account_role` - 账户角色
- `iami_membership` - 成员关系
- `iami_membership_tag_dict` - 成员标签字典
- `iami_membership_tag` - 成员标签关系

#### 标签与平台（2 张）
- `iami_user_tag_dict` - 用户标签字典
- `iami_user_tag` - 用户标签关系
- `iami_platform` - 三方平台字典
- `iami_platform_audit_log` - 平台变更审计

#### 日志与变更（6 张）
- `iami_user_real_name_log` - 用户实名记录
- `iami_account_real_name_log` - 账户实名记录
- `iami_account_change_log` - 账户变更记录
- `iami_account_real_name_change_log` - 账户实名变更历史
- `iami_membership_audit_log` - 成员关系审计（V3）
- `iami_user_merge_log` - 用户合并记录（P0 新增）

#### 控制台域（1 张）
- `iami_operator` - 控制台操作员凭证（V7：一人一凭证、SHA-256 存证、服务端固定角色集）

**总计：26 张 iami_* 表**（另有框架级 `audit_log` 1 张，framework4j-audit hash 链，非 iami_ 前缀）

---

## 二、用户域（5 张）

### 2.1 `iami_user`（用户基础表）

**类型**：实体表

```sql
CREATE TABLE iami_user (
    id                  BIGINT          PRIMARY KEY,                 -- 雪花 ID
    nickname            VARCHAR(30)     NOT NULL,                    -- 昵称
    avatar_url          VARCHAR(255)    NOT NULL DEFAULT '',         -- 头像
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',   -- ACTIVE/FROZEN/CANCELLED
    default_account_id  BIGINT          NOT NULL DEFAULT 0,         -- 默认账户
    attributes          JSONB           NOT NULL DEFAULT '{}'::jsonb, -- 动态属性（备用）
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT ck_user_status CHECK (status IN ('ACTIVE', 'FROZEN', 'CANCELLED'))
);

-- 索引
CREATE INDEX idx_user_status ON iami_user (status, is_deleted);
CREATE INDEX idx_user_created ON iami_user (created_at);
CREATE INDEX idx_user_attributes ON iami_user USING GIN (attributes);
```

**字段说明**：
- `id`：雪花算法生成（应用层）
- `status`：用户状态，使用 `varchar` + `CHECK` 约束（禁 ENUM）
- `default_account_id`：默认账户（创建用户时自动创建个人号并设置）
- `attributes`：动态属性 JSONB，预留扩展位（如性别、生日等）
- `is_deleted`：软删除标记，配合部分唯一索引

### 2.2 `iami_user_phone`（用户绑定手机）

**类型**：实体表（1:N）

```sql
CREATE TABLE iami_user_phone (
    id                  BIGINT          PRIMARY KEY,
    user_id             BIGINT          NOT NULL,                    -- FK→iami_user.id（应用层）
    phone_hash          CHAR(64)        NOT NULL,                    -- SHA-256 哈希
    phone_encrypted     BYTEA           NOT NULL,                    -- AES 加密
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,      -- 是否主手机
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT uk_user_phone UNIQUE (user_id, phone_hash, is_deleted)
    -- 部分唯一索引：逻辑删除的允许重新绑定
);

-- 部分唯一索引（PG 9.5+）
CREATE UNIQUE INDEX uk_user_phone_primary 
    ON iami_user_phone (user_id) 
    WHERE is_primary = TRUE AND is_deleted = FALSE;

-- 通用索引
CREATE INDEX idx_phone_user ON iami_user_phone (user_id, is_deleted);
CREATE INDEX idx_phone_hash ON iami_user_phone (phone_hash);
```

**字段说明**：
- `phone_hash`：用于精确查找（`WHERE phone_hash = ?`）
- `phone_encrypted`：用于业务展示（解密后脱敏）
- `is_primary`：一个用户只能有一个主手机
- **部分唯一索引**：确保每个用户只有一个主手机（即使有历史绑定记录）

### 2.3 `iami_user_email`（用户绑定邮箱）

**类型**：实体表（1:N）

```sql
CREATE TABLE iami_user_email (
    id                  BIGINT          PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    email               VARCHAR(255)    NOT NULL,
    is_primary          BOOLEAN         NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT ck_email_format CHECK (email ~* '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$')
);

-- 部分唯一索引
CREATE UNIQUE INDEX uk_user_email_active 
    ON iami_user_email (email) 
    WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX uk_user_email_primary 
    ON iami_user_email (user_id) 
    WHERE is_primary = TRUE AND is_deleted = FALSE;

CREATE INDEX idx_email_user ON iami_user_email (user_id, is_deleted);
```

### 2.4 `iami_user_third_party_bind`（用户三方平台绑定）

**类型**：实体表（N:N 中间表）

```sql
CREATE TABLE iami_user_third_party_bind (
    id                      BIGINT          PRIMARY KEY,
    user_id                 BIGINT          NOT NULL,
    platform_id             BIGINT          NOT NULL,                -- FK→iami_platform.id
    third_party_uid         VARCHAR(255)    NOT NULL,                -- 平台 openid
    third_party_unionid     VARCHAR(255)    NOT NULL DEFAULT '',     -- 平台 unionid
    nickname                VARCHAR(255)    NOT NULL DEFAULT '',     -- 平台昵称（冗余）
    avatar_url              VARCHAR(255)    NOT NULL DEFAULT '',     -- 平台头像（冗余）
    extra                   JSONB           NOT NULL DEFAULT '{}'::jsonb, -- 平台特有属性
    bound_at                TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    unbound_at              TIMESTAMPTZ,                             -- 解绑时间
    is_deleted              BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT uk_user_platform UNIQUE (user_id, platform_id, third_party_uid, is_deleted)
);

CREATE INDEX idx_bind_user ON iami_user_third_party_bind (user_id, is_deleted);
CREATE INDEX idx_bind_platform ON iami_user_third_party_bind (platform_id, is_deleted);
CREATE INDEX idx_bind_uid ON iami_user_third_party_bind (third_party_uid, platform_id);
CREATE INDEX idx_bind_extra ON iami_user_third_party_bind USING GIN (extra);
```

### 2.5 `iami_user_real_name`（用户实名）

**类型**：实体表（1:1 扩展）

```sql
CREATE TABLE iami_user_real_name (
    user_id             BIGINT          PRIMARY KEY,                 -- PK = FK
    real_name           VARCHAR(50)     NOT NULL,
    id_type             VARCHAR(20)     NOT NULL DEFAULT 'ID_CARD',  -- ID_CARD/PASSPORT
    id_no_hash          CHAR(64)        NOT NULL,                    -- SHA-256 哈希
    id_no_encrypted     BYTEA           NOT NULL,                    -- AES 加密
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT ck_id_type CHECK (id_type IN ('ID_CARD', 'PASSPORT'))
);

CREATE UNIQUE INDEX uk_id_no_hash ON iami_user_real_name (id_no_hash);
```

**说明**：
- PK = `user_id`（一对一关系）
- 实名不可撤销（无 `is_deleted` 字段）
- 身份证号哈希全局唯一（防重复实名）

---

## 三、账户域（6 张）

### 3.1 `iami_account`（账户基础表）

**类型**：实体表

```sql
CREATE TABLE iami_account (
    id                  BIGINT          PRIMARY KEY,
    name                VARCHAR(100)    NOT NULL,                    -- 账户名称
    type                VARCHAR(20)     NOT NULL,                    -- PERSONAL/ENTERPRISE
    status              VARCHAR(20)     NOT NULL DEFAULT 'ACTIVE',   -- ACTIVE/FROZEN/CANCELLED
    attributes          JSONB           NOT NULL DEFAULT '{}'::jsonb, -- 动态属性
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT ck_account_type CHECK (type IN ('PERSONAL', 'ENTERPRISE')),
    CONSTRAINT ck_account_status CHECK (status IN ('ACTIVE', 'FROZEN', 'CANCELLED'))
);

CREATE INDEX idx_account_type_status ON iami_account (type, status, is_deleted);
CREATE INDEX idx_account_name ON iami_account (name, is_deleted);
CREATE INDEX idx_account_attributes ON iami_account USING GIN (attributes);
```

**说明**：
- 升级流程：UPDATE `type` 从 `PERSONAL` 改为 `ENTERPRISE`（原地升级）
- 未来扩展：`type` 字段预留 `FAMILY`/`CLASS` 等

### 3.2 `iami_account_address`（账户收件地址）

**类型**：实体表（1:N）

```sql
CREATE TABLE iami_account_address (
    id                  BIGINT          PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    province            VARCHAR(50)     NOT NULL DEFAULT '',
    city                VARCHAR(50)     NOT NULL DEFAULT '',
    district            VARCHAR(50)     NOT NULL DEFAULT '',
    street              VARCHAR(100)    NOT NULL DEFAULT '',
    detail              VARCHAR(255)    NOT NULL DEFAULT '',
    postal_code         VARCHAR(20)     NOT NULL DEFAULT '',
    coordinate          VARCHAR(50)     NOT NULL DEFAULT '',         -- 经纬度 JSON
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
```

### 3.3 `iami_account_tag_dict`（账户标签字典）

**类型**：字典表（serial + UNIQUE）

```sql
CREATE TABLE iami_account_tag_dict (
    id                  SERIAL          PRIMARY KEY,                 -- int4，自增
    category            VARCHAR(50)     NOT NULL,                    -- 行业/规模/地区...
    tag_value           VARCHAR(100)    NOT NULL,                    -- 标签值
    label               VARCHAR(100)    NOT NULL DEFAULT '',         -- 显示名称
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_account_tag_dict UNIQUE (category, tag_value)
);

CREATE INDEX idx_account_tag_dict_category ON iami_account_tag_dict (category, sort_order);
```

**说明**：
- 使用 `SERIAL`（int4）作为 PK，符合标签字典表规范
- `(category, tag_value)` 唯一
- `tag_id` 通过应用层查找/创建后存入 `iami_account_tag.tag_id`

### 3.4 `iami_account_tag`（账户标签关系）

**类型**：关系表（多对多）

```sql
CREATE TABLE iami_account_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    tag_id              INT             NOT NULL,                    -- FK→iami_account_tag_dict.id
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_account_tag UNIQUE (account_id, tag_id)
);

CREATE INDEX idx_account_tag_account ON iami_account_tag (account_id);
CREATE INDEX idx_account_tag_tag ON iami_account_tag (tag_id);
```

**说明**：
- 采用**简化版标签方案**（不引入 intarray 复杂度）
- 应用层负责标签字典的查询和创建
- 业务查询时 JOIN `iami_account_tag_dict` 获取标签名

### 3.5 `iami_enterprise_attr`（企业属性）

**类型**：扩展表（1:1 继承）

```sql
CREATE TABLE iami_enterprise_attr (
    account_id          BIGINT          PRIMARY KEY,                 -- PK = FK
    name                VARCHAR(100)    NOT NULL,                    -- 企业名
    industry            VARCHAR(50)     NOT NULL DEFAULT '',
    province            VARCHAR(50)     NOT NULL DEFAULT '',
    city                VARCHAR(50)     NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_enterprise_industry ON iami_enterprise_attr (industry);
CREATE INDEX idx_enterprise_region ON iami_enterprise_attr (province, city);
```

**说明**：
- PK = `account_id`，与 `iami_account` 1:1
- 只有 `type = 'ENTERPRISE'` 的账户才会有这条记录
- 个人账户创建时**不插入**此表；升级时插入

### 3.6 `iami_account_real_name`（账户实名 - 版本化）

**类型**：实体表（版本化）

```sql
CREATE TABLE iami_account_real_name (
    account_id              BIGINT          NOT NULL,
    version                 INT             NOT NULL DEFAULT 1,      -- 版本号
    legal_person_user_id    BIGINT          NOT NULL,                -- 法人用户 ID
    credit_no_hash          CHAR(64)        NOT NULL,                -- 信用代码哈希
    credit_no_encrypted     BYTEA           NOT NULL,                -- 信用代码加密
    full_name               VARCHAR(100)    NOT NULL,                -- 企业全称
    business_scope          TEXT            NOT NULL DEFAULT '',     -- 经营范围
    verified_at             TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,  -- 首次实名时间（不可变）
    updated_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,  -- 最近变更
    is_current              BOOLEAN         NOT NULL DEFAULT TRUE,   -- 是否当前版本
    created_at              TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    PRIMARY KEY (account_id, version)
);

-- 当前版本唯一（一个账户只有一个当前版本）
CREATE UNIQUE INDEX uk_account_real_name_current 
    ON iami_account_real_name (account_id) 
    WHERE is_current = TRUE;

-- 信用代码当前版本唯一（防重复实名）
CREATE UNIQUE INDEX uk_credit_no_current 
    ON iami_account_real_name (credit_no_hash) 
    WHERE is_current = TRUE;

-- 查询当前版本索引
CREATE INDEX idx_account_real_name_user 
    ON iami_account_real_name (account_id, is_current) 
    WHERE is_current = TRUE;
```

**说明**：
- 复合主键 `(account_id, version)` 支持版本化
- 每次变更：新版本 `is_current = TRUE`，旧版本 `is_current = FALSE`
- 首次实名时间 `verified_at` 不可变（保留原始时间）

---

## 四、成员关系域（4 张）

### 4.1 `iami_account_role`（账户角色）

**类型**：字典表

```sql
CREATE TABLE iami_account_role (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL DEFAULT 0,         -- 0=系统角色，否则=账户自定义
    name                VARCHAR(50)     NOT NULL,                    -- owner/legal_person/member/sales...
    display_name        VARCHAR(50)     NOT NULL DEFAULT '',
    is_system           BOOLEAN         NOT NULL DEFAULT FALSE,     -- 是否系统内置
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT uk_role UNIQUE (account_id, name, is_deleted)
);

CREATE INDEX idx_role_account ON iami_account_role (account_id, is_deleted);
CREATE INDEX idx_role_system ON iami_account_role (name) WHERE is_system = TRUE;
```

**说明**：
- 系统角色：`account_id = 0`，全局唯一
- 自定义角色：`account_id > 0`，属于特定账户
- 同一账户内 `name` 唯一

### 4.2 `iami_membership`（成员关系）

**类型**：关系表（核心）

```sql
CREATE TABLE iami_membership (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    user_id             BIGINT          NOT NULL,
    role_id             BIGINT          NOT NULL,                    -- FK→iami_account_role.id
    status              VARCHAR(20)     NOT NULL DEFAULT 'PENDING',  -- PENDING/ACTIVE/SUSPENDED/REMOVED/REJECTED
    invited_by          BIGINT          NOT NULL DEFAULT 0,          -- 邀请人 user_id
    remark              VARCHAR(255)    NOT NULL DEFAULT '',         -- 邀请备注（对应接口 remark 字段）
    joined_at           TIMESTAMPTZ,                                -- 接受时间
    left_at             TIMESTAMPTZ,                                -- 离开时间
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_deleted          BOOLEAN         NOT NULL DEFAULT FALSE,
    
    CONSTRAINT ck_membership_status 
        CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REMOVED', 'REJECTED'))
);

-- 部分唯一索引：同一用户在同一账户同一角色只能有一个 active 关系
CREATE UNIQUE INDEX uk_membership_active 
    ON iami_membership (account_id, user_id, role_id) 
    WHERE status = 'ACTIVE' AND is_deleted = FALSE;

CREATE INDEX idx_membership_user ON iami_membership (user_id, status, is_deleted);
CREATE INDEX idx_membership_account ON iami_membership (account_id, status, is_deleted);
CREATE INDEX idx_membership_role ON iami_membership (role_id);
```

**说明**：
- 5 态状态机：`PENDING` → `ACTIVE` → `SUSPENDED`/`REMOVED`/`REJECTED`
- 部分唯一索引确保同一用户在同一账户同一角色不重复
- 一个用户在同一账户可有多个 `ACTIVE` 关系（多角色）

### 4.3 `iami_membership_tag_dict`（成员标签字典）

**类型**：字典表

```sql
CREATE TABLE iami_membership_tag_dict (
    id                  SERIAL          PRIMARY KEY,
    category            VARCHAR(50)     NOT NULL,
    tag_value           VARCHAR(100)    NOT NULL,
    label               VARCHAR(100)    NOT NULL DEFAULT '',
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_membership_tag_dict UNIQUE (category, tag_value)
);
```

### 4.4 `iami_membership_tag`（成员标签关系）

```sql
CREATE TABLE iami_membership_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    membership_id       BIGINT          NOT NULL,                    -- FK→iami_membership.id
    tag_id              INT             NOT NULL,                    -- FK→iami_membership_tag_dict.id
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_membership_tag UNIQUE (membership_id, tag_id)
);

CREATE INDEX idx_membership_tag_membership ON iami_membership_tag (membership_id);
```

---

## 五、平台与标签（3 张）

### 5.1 `iami_user_tag_dict`（用户标签字典）

**类型**：字典表

```sql
CREATE TABLE iami_user_tag_dict (
    id                  SERIAL          PRIMARY KEY,
    category            VARCHAR(50)     NOT NULL,
    tag_value           VARCHAR(100)    NOT NULL,
    label               VARCHAR(100)    NOT NULL DEFAULT '',
    sort_order          INT             NOT NULL DEFAULT 0,
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_user_tag_dict UNIQUE (category, tag_value)
);
```

### 5.2 `iami_user_tag`（用户标签关系）

```sql
CREATE TABLE iami_user_tag (
    id                  BIGSERIAL       PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    tag_id              INT             NOT NULL,                    -- FK→iami_user_tag_dict.id
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT uk_user_tag UNIQUE (user_id, tag_id)
);

CREATE INDEX idx_user_tag_user ON iami_user_tag (user_id);
```

### 5.3 `iami_platform`（三方平台字典）

**类型**：字典表（业务标识 + 透传 JSON）

```sql
CREATE TABLE iami_platform (
    id                  BIGSERIAL       PRIMARY KEY,
    platform_type       VARCHAR(50)     NOT NULL,                    -- douyin/wechat/...
    platform_name       VARCHAR(100)    NOT NULL,                    -- 抖音/微信
    icon_url            VARCHAR(255)    NOT NULL DEFAULT '',
    bind_count_limit    INT             NOT NULL DEFAULT 1,          -- 单用户最大绑定数
    sort_order          INT             NOT NULL DEFAULT 0,
    is_active           BOOLEAN         NOT NULL DEFAULT TRUE,
    platform_ext        JSONB           NOT NULL DEFAULT '{}'::jsonb, -- 认证服务可用可不用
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
```

**说明**：
- `platform_ext` 是透传字段，本系统不读不解析
- 认证服务可用可不用，本系统毫不知情

---

## 六、日志与变更（4 张）

### 6.1 `iami_user_real_name_log`（用户实名记录）

**类型**：日志表

```sql
CREATE TABLE iami_user_real_name_log (
    id                  BIGSERIAL       PRIMARY KEY,
    user_id             BIGINT          NOT NULL,
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    process_data        JSONB           NOT NULL DEFAULT '{}'::jsonb  -- 脱敏过程数据
);

CREATE INDEX idx_user_real_name_log_user ON iami_user_real_name_log (user_id, verified_at);
CREATE INDEX idx_user_real_name_log_data ON iami_user_real_name_log USING GIN (process_data);
```

### 6.2 `iami_account_real_name_log`（账户实名记录）

**类型**：日志表

```sql
CREATE TABLE iami_account_real_name_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    version             INT             NOT NULL,
    verified_at         TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    process_data        JSONB           NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX idx_account_real_name_log_account 
    ON iami_account_real_name_log (account_id, version, verified_at);
```

### 6.3 `iami_account_change_log`（账户变更记录）

**类型**：日志表

```sql
CREATE TABLE iami_account_change_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    change_type         VARCHAR(50)     NOT NULL,                    -- TYPE_UPGRADE/NAME_CHANGE/STATUS_CHANGE...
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
```

### 6.4 `iami_account_real_name_change_log`（账户实名变更历史）

**类型**：日志表

```sql
CREATE TABLE iami_account_real_name_change_log (
    id                  BIGSERIAL       PRIMARY KEY,
    account_id          BIGINT          NOT NULL,
    change_type         VARCHAR(50)     NOT NULL,                    -- LEGAL_PERSON/FULL_NAME/CREDIT_NO/BUSINESS_SCOPE
    before_value        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value         JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id         BIGINT          NOT NULL,
    approver_id         BIGINT          NOT NULL DEFAULT 0,
    approval_status     VARCHAR(20)     NOT NULL DEFAULT 'PENDING',  -- PENDING/APPROVED/REJECTED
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
```

### 6.5 `iami_platform_audit_log`（平台变更审计）

**类型**：日志表

```sql
CREATE TABLE iami_platform_audit_log (
    id                  BIGSERIAL       PRIMARY KEY,
    platform_id         BIGINT          NOT NULL,
    action              VARCHAR(50)     NOT NULL,                    -- CREATE/UPDATE/ACTIVATE/DEACTIVATE/DELETE
    before_value        JSONB           NOT NULL DEFAULT '{}'::jsonb,
    after_value         JSONB           NOT NULL DEFAULT '{}'::jsonb,
    operator_id         BIGINT          NOT NULL,
    operator_ip         VARCHAR(50)     NOT NULL DEFAULT '',
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT ck_platform_action 
        CHECK (action IN ('CREATE', 'UPDATE', 'ACTIVATE', 'DEACTIVATE', 'DELETE'))
);

CREATE INDEX idx_platform_audit_platform ON iami_platform_audit_log (platform_id, created_at);
```

### 6.6 `iami_user_merge_log`（用户合并记录）

**类型**：日志表（P0 新增）

```sql
CREATE TABLE iami_user_merge_log (
    id                  BIGSERIAL       PRIMARY KEY,
    source_user_id      BIGINT          NOT NULL,                    -- 被合并用户（吸收后 CANCELLED）
    target_user_id      BIGINT          NOT NULL,                    -- 合并目标用户（保留）
    conflict_strategy   VARCHAR(20)     NOT NULL DEFAULT 'SKIP',     -- SKIP/OVERWRITE
    merged_phones       INT             NOT NULL DEFAULT 0,          -- 迁移手机数
    merged_emails       INT             NOT NULL DEFAULT 0,          -- 迁移邮箱数
    merged_binds        INT             NOT NULL DEFAULT 0,          -- 迁移三方绑定数
    merged_memberships  INT             NOT NULL DEFAULT 0,          -- 迁移成员关系数
    skipped_conflicts   JSONB           NOT NULL DEFAULT '[]'::jsonb,-- 跳过的冲突详情
    reason              VARCHAR(255)    NOT NULL DEFAULT '',
    operator_id         BIGINT          NOT NULL,                    -- 操作人（客服/管理员）
    created_at          TIMESTAMPTZ     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_merge_source ON iami_user_merge_log (source_user_id);
CREATE INDEX idx_user_merge_target ON iami_user_merge_log (target_user_id);
CREATE INDEX idx_user_merge_created ON iami_user_merge_log (created_at);
COMMENT ON TABLE iami_user_merge_log IS '用户合并记录表';
COMMENT ON COLUMN iami_user_merge_log.source_user_id IS '被合并用户（吸收后 CANCELLED）';
COMMENT ON COLUMN iami_user_merge_log.target_user_id IS '合并目标用户（保留）';
```

---

## 七、字段加密方案

### 7.1 加密字段清单

| 表 | 字段 | 加密方式 | 用途 |
|---|------|---------|------|
| `iami_user_phone` | `phone_encrypted` | AES-256-GCM | 业务展示（脱敏后） |
| `iami_user_real_name` | `id_no_encrypted` | AES-256-GCM | 实名查询 |
| `iami_account_real_name` | `credit_no_encrypted` | AES-256-GCM | 信用代码查询 |

### 7.2 哈希索引

| 表 | 字段 | 用途 |
|---|------|------|
| `iami_user_phone` | `phone_hash` | 精确查找（手机号查用户） |
| `iami_user_real_name` | `id_no_hash` | 实名查重 |
| `iami_account_real_name` | `credit_no_hash` | 企业实名查重 |

### 7.3 加密存储示例

```sql
-- 插入时（应用层）
INSERT INTO iami_user_phone (user_id, phone_hash, phone_encrypted, is_primary, is_deleted)
VALUES (
    123,
    encode(sha256('13812345678'::bytea), 'hex'),    -- 哈希
    pgp_sym_encrypt('13812345678', 'master_key'),   -- 加密
    TRUE,
    FALSE
);

-- 查询时（应用层）
SELECT 
    user_id,
    pgp_sym_decrypt(phone_encrypted, 'master_key') AS phone  -- 解密
FROM iami_user_phone
WHERE phone_hash = encode(sha256('13812345678'::bytea), 'hex')
    AND is_deleted = FALSE;
```

> **注意**：实际加密在应用层做（Java AES-256-GCM），数据库只存储加密结果。PGP 是 PostgreSQL 原生加密的备选方案。

---

## 八、ER 关系图（核心表）

```
┌─────────────┐       ┌──────────────┐        ┌────────────────┐
│ iami_user  │1───N──│ user_phone   │        │ user_real_name │
│             │       └──────────────┘        │ PK: user_id    │
│             │1───N──┌──────────────┐        └────────────────┘
│             │       │ user_email   │
│             │       └──────────────┘
│             │1───N──┌──────────────────┐    ┌─────────────────┐
│             │       │ third_party_bind │N──1│ iami_platform  │
└─────────────┘       └──────────────────┘    └─────────────────┘
       │1                       
       │                       
       │N                       
┌────────────────┐       ┌──────────────────┐
│ iami_account  │1──N───│ iami_membership │N──1┌──────────────┐
│                │       │                  │    │ account_role │
│                │1──1───│ enterprise_attr  │    └──────────────┘
│                │1──1───│ account_real_name│
└────────────────┘       └──────────────────┘
       │1
       │1
┌────────────────┐
│ account_address│
└────────────────┘
```

---

## 九、表清单（最终）

| # | 表名 | 类型 | 说明 |
|---|------|------|------|
| 1 | `iami_user` | 实体表 | 用户基础 |
| 2 | `iami_user_phone` | 实体表 | 用户手机（1:N） |
| 3 | `iami_user_email` | 实体表 | 用户邮箱（1:N） |
| 4 | `iami_user_third_party_bind` | 关系表 | 三方平台绑定（N:N） |
| 5 | `iami_user_real_name` | 扩展表 | 用户实名（1:1） |
| 6 | `iami_user_real_name_log` | 日志表 | 实名记录 |
| 7 | `iami_account` | 实体表 | 账户基础 |
| 8 | `iami_account_address` | 实体表 | 收件地址（1:N） |
| 9 | `iami_account_tag_dict` | 字典表 | 账户标签字典 |
| 10 | `iami_account_tag` | 关系表 | 账户标签关系 |
| 11 | `iami_enterprise_attr` | 扩展表 | 企业属性（1:1） |
| 12 | `iami_account_real_name` | 实体表 | 账户实名（版本化） |
| 13 | `iami_account_real_name_log` | 日志表 | 实名记录 |
| 14 | `iami_account_real_name_change_log` | 日志表 | 实名变更历史 |
| 15 | `iami_account_change_log` | 日志表 | 账户变更 |
| 16 | `iami_account_role` | 字典表 | 账户角色 |
| 17 | `iami_membership` | 关系表 | 成员关系 |
| 18 | `iami_membership_tag_dict` | 字典表 | 成员标签字典 |
| 19 | `iami_membership_tag` | 关系表 | 成员标签 |
| 20 | `iami_user_tag_dict` | 字典表 | 用户标签字典 |
| 21 | `iami_user_tag` | 关系表 | 用户标签 |
| 22 | `iami_platform` | 字典表 | 三方平台 |
| 23 | `iami_platform_audit_log` | 日志表 | 平台变更审计 |
| 24 | `iami_user_merge_log` | 日志表 | 用户合并记录（P0） |
| 25 | `iami_membership_audit_log` | 日志表 | 成员关系审计（V3） |
| 26 | `iami_operator` | 凭证表 | 控制台操作员凭证（V7） |

**总计：26 张 iami_* 表**（另有框架级 `audit_log` 1 张，framework4j-audit，非 iami_ 前缀）

---

## 十、关键设计要点

### 10.1 ID 生成策略

| 表类型 | ID 类型 | 生成方式 |
|--------|--------|---------|
| 实体表 | BIGINT | 雪花算法（应用层） |
| 关系表 | BIGSERIAL | PostgreSQL 自增 |
| 字典表 | SERIAL (int4) | PostgreSQL 自增 |
| 日志表 | BIGSERIAL | PostgreSQL 自增 |

### 10.2 软删除与唯一性

- 所有实体表：`is_deleted BOOLEAN DEFAULT FALSE`
- 唯一约束使用**部分唯一索引**：`WHERE is_deleted = FALSE`
- 逻辑删除后允许重新绑定/创建（防误删冲突）

### 10.3 状态字段约定

- 类型：`VARCHAR(20)` + `CHECK` 约束
- 状态值：大写英文（`ACTIVE` / `FROZEN` / `CANCELLED`）
- 禁 `ENUM` 类型（不利于扩展）

### 10.4 必备字段

每张表根据类型有对应的必备字段：

| 表类型 | id | created_at | updated_at | is_deleted |
|--------|---|---|---|---|
| 实体表 | ✅ | ✅ | ✅ | ✅ |
| 关系表 | ✅ | ✅ | - | - |
| 字典表 | ✅ | ✅ | ✅ | - |
| 日志表 | ✅ | ✅ | - | - |
| 扩展表 | ✅ | ✅ | ✅ | 按需 |

### 10.5 索引策略

- **B-Tree**：常规查询（状态、时间、外键）
- **GIN**：JSONB 字段
- **部分唯一索引**：软删除场景下的唯一性约束

### 10.6 禁用项（铁律）

- ❌ 外键约束（应用层保证一致性）
- ❌ `ENUM` 类型（用 `varchar` + `CHECK`）
- ❌ 存储过程 / 触发器
- ❌ `SELECT *`
- ❌ `TRUNCATE`

---

## 十一、配套规范引用

| 规范 | 用途 |
|------|------|
| `PostgreSQL 1.开发规范v1.2.md` | 表设计 + SQL 开发 |
| `PostgreSQL 2.数据库表分类与命名规范.md` | 表分类 + 命名 |
| `PostgreSQL 3.系统标签能力开发规范v1.3.md` | 标签系统（intarray） |
| `PostgreSQL 4.动态属性 (EAV) 设计规范.md` | JSONB 动态属性 |

**P0 必查 5 项**：✅ 主键 ✅ 禁 SELECT* ✅ 追踪注释 ✅ JSONB GIN 索引 ✅ 无外键

---

## 八、控制台域（1 张，V7）

### 8.1 `iami_operator`（控制台操作员凭证）

**类型**：凭证表（一人一凭证；明文 key 不落库，仅存 SHA-256）

```sql
CREATE TABLE iami_operator (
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
```

- 播种来源：`iam4j.auth.operators` 名单 + 旧 `iam4j.auth.operator-key`（console-admin，全量角色）
- 登录签发的 token `uid` claim = 本表 `id` → OperatorContext / `@Auditable` / 两张域审计表自动归因
- v1.5：登录请求体不再接受客户端自报 roles（服务端固定）

---

**文档结束。本设计为 `iam4j-identity` 提供了完整的 PostgreSQL 数据库结构，遵循 `mc-database-spec` v1.2 规范，可直接作为 Flyway 迁移脚本的输入。**
