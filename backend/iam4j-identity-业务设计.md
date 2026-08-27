# iam4j-identity（用户系统服务）设计方案

> **命名约定**：项目代码名为 **`iam4j-identity`**（Maven groupId `com.fun.commons.iam4j`，Java 包名 `com.fun.commons.iam4j.identity`），中文名"**用户系统服务**"。
> **定位演进**：原"用户中台（UMP）"→"用户系统服务"→"`iam4j-identity`"（IAM 套件中的身份数据模块）。
> **核心边界**：不包含权限（RBAC）和身份验证（认证），专注用户与帐户的身份数据管理。

---

## 一、系统定位与边界

### 1.1 系统职责（做什么）

| 领域 | 职责 |
|------|------|
| 用户管理 | 用户创建、绑定（手机/邮箱/三方）、标签、状态（正常/冻结/注销） |
| 帐户管理 | 帐户创建、类型（个人/企业/可扩展）、标签、状态、升级 |
| 成员关系 | 帐户-用户归属关系、角色定义（标识性）、邀请/移除/状态流转 |
| 实名管理 | 个人实名、企业实名、实名记录留痕、实名唯一性约束 |
| 帐户可用性 | 查询用户可用帐户列表、设置/查询默认帐户 |

### 1.2 系统边界外（不做什么）

| 排除项 | 归属 | 与用户系统的关系 |
|--------|------|------------------|
| **身份验证** | 认证服务 | 调用用户系统获取用户身份信息、绑定关系，完成登录验证、Token 签发 |
| **权限控制** | 权限服务 | 调用用户系统获取帐户、成员、角色数据，自行做权限映射和资源鉴权 |
| **会话管理** | 应用层 | 应用层自行维护当前操作帐户，用户系统仅提供"可用帐户列表"和"默认帐户" |

### 1.3 与外部服务的协作

```
              应用层 / 业务服务（调用方）
                      │
                      │ 调用用户系统 API
                      ▼
    ┌──────────────────────────────────────────┐
    │          iam4j-identity（本系统）            │
    │                                          │
    │   用户管理   │   帐户管理   │   成员关系   │
    │   实名管理   │   默认帐户   │   标签管理   │
    │                                          │
    │   排除：身份验证 · 权限控制 · 会话管理     │
    └────┬───────────────┬───────────────┬─────┘
         │               │               │
    认证服务(外部)   权限服务(外部)    数据存储
    读取用户身份     读取帐户/角色
```

### 1.4 三个核心概念对照

| 维度 | 用户 User | 帐户 Account | 成员关系 Membership |
|------|----------|-------------|---------------------|
| 数量 | 一个 = 一个自然人 | 一个 = 一个权益实体 | 一条 = 一对（用户-帐户）连接 |
| 代表 | 登录身份 | 数据/权益归属 | 代理身份 |
| 核心属性 | 头像/昵称/手机/邮箱 | 名称/类型/标签 | 角色/状态/有效期 |
| 登录 | ✅ 是 | ❌ 否 | — |
| 持有资产 | ❌ 否 | ✅ 是 | — |
| 可独立存在 | ❌ 否（需挂靠至少一个个人号） | ✅ 是 | ❌ 否 |
| 一对多 | 1 用户 → N 帐户 | 1 帐户 → N 成员关系 | 1 关系 → 1 角色 |

**核心关系**：用户登录 → 选帐户身份 → 通过成员关系行使权益。三者解耦，帐户可独立存在（无用户也可实名、交易），用户必须挂在帐户下。

### 1.5 接口调用方模型（对内不对外）

> **关键约束**：本系统提供的所有 API 都是 **B2B 内部接口**（Server-to-Server），**只服务系统内部调用方，不直接面向终端用户，也不开放给第三方**。

#### 1.5.1 接口的两层模型

| 层级 | 含义 | 本系统的定位 |
|------|------|------------|
| **B2B 内部 API** | 服务之间调用（Server-to-Server） | ✅ 本系统提供的全部 API |
| **B2C/B2B2C 对外 API** | 终端用户、第三方开发者直接调用 | ❌ 本系统**不提供** |

**绝不提供**：
- 面向浏览器的 RESTful API（无 CORS、无 cookie 鉴权）
- 面向移动 App 直连的 API
- 面向第三方开发者的开放平台 API
- 任何形式的 OAuth client_credentials 模式让外部获取 token

#### 1.5.2 允许的调用方（系统内部服务）

| 调用方 | 用途 | 鉴权方式 |
|--------|------|----------|
| **应用层服务** | 业务场景调用（创建用户、查询帐户、写入绑定等） | S2S Token + 服务名白名单 |
| **认证服务** | 登录时读取用户/绑定信息、第三方 OAuth 回调写入绑定 | S2S Token + mTLS |
| **权限服务** | 读取帐户/成员/角色数据做权限映射 | S2S Token + 内网 IP 白名单 |
| **运营管理后台** | 平台配置、强制解冻、审计查询 | Admin S2S Token + 强校验 + 二次确认 |
| **数据同步服务** | 批量同步用户/帐户数据到数仓 | S2S Token + 限流 |

#### 1.5.3 鉴权约定

所有接口必须携带 S2S 服务间凭证：

```http
POST /users/{user_id}/third-party-binds
Authorization: Bearer <S2S service token>
X-Service-Name: auth-service       ← 调用方服务名
X-Request-Id: 5f8a3b2c-...        ← 链路追踪
X-User-Id: U_001                  ← 操作主体（认证后的用户）
X-User-Roles: ["member"]          ← 当前角色（由认证服务注入）
```

**S2S Token 的特点**：
- 由**认证服务**签发，服务实例启动时获取
- 包含**调用方服务名** + **过期时间**（短时效，如 1 小时）
- **不包含用户身份**——用户身份通过 `X-User-Id` 头传递
- Token 泄漏影响范围**限于内网**，定期轮转

#### 1.5.4 与对外 API 的本质区别

| 维度 | 对外 API（B2C/三方） | 对内 API（**本系统**） |
|------|---------------------|----------------------|
| 调用方 | 浏览器、App、第三方 | 其它微服务 |
| 鉴权 | OAuth2.0、用户 JWT | S2S Token |
| 限流 | 按用户/IP 严格 | 按服务实例 |
| 输入校验 | 防恶意输入 | 标准校验 |
| 接口稳定性 | 多版本共存、强承诺 | 内部协调，灵活迭代 |
| 错误信息 | 用户友好 | 内部错误码 |
| 文档 | OpenAPI 公开 | 团队 Wiki |
| 是否暴露给用户 | 是 | **绝不** |

#### 1.5.5 对用户/第三方透明原则

**用户视角**：
- 用户登录、看资料、绑定抖音号，所有交互**只与应用层对话**
- 用户**不知道**用户系统的存在
- 不会看到任何"用户系统"的提示、错误、链接

**第三方视角**：
- 抖音/微信/小红书的开放平台是独立的开放生态
- 它们与本系统无直接关系（认证服务对接三方，本系统对接认证服务）
- 不存在"第三方开发者接入本系统"的概念

#### 1.5.6 错误响应规范

```json
// 内部错误（详细信息，便于排查）
{
  "error_code": "USER_NOT_FOUND",
  "error_message": "用户 U_999 不存在",
  "trace_id": "5f8a3b2c-...",
  "service": "user-system",
  "timestamp": "2026-07-09T02:30:00Z"
}

// 业务错误（结构化错误码）
{
  "error_code": "ALREADY_BOUND",
  "error_message": "用户已绑定该抖音号",
  "context": { "existing_bind_id": 10001 }
}
```

**注意**：错误响应中**不包含** stack trace、SQL 细节、内部表名（避免给内部调用方造成信息泄漏，但实际都是可信服务，仅作为编码规范）。

#### 1.5.7 内外边界架构图

> 直观展示"对外透明、对内服务"的隔离边界。

```
┌─────────────────────────────────────────────────────────────────┐
│ ✗ 外部世界（不接触本系统）                                         │
│                                                                 │
│   终端用户           第三方开发者            三方开放平台          │
│  （浏览器/App）    （开放平台调用方）      （抖音/微信/小红书）    │
│                                                                 │
│           ✗ 禁止直接调用本系统                                    │
└─────────────────────────────────────────────────────────────────┘
                              │
                              │ 通过应用层间接访问
                              ▼
┌─────────────────────────────────────────────────────────────────┐
│ ✓ 系统内部（可调用本系统）                                         │
│                                                                 │
│   应用层        认证服务       权限服务        运营后台            │
│     │             │             │              │                 │
│     └─────────────┴─────────────┴──────────────┘                 │
│                          │                                      │
│                          ▼ S2S 内部 API                          │
│              ┌────────────────────────┐                         │
│              │  iam4j-identity（本服务） │                         │
│              └────────────────────────┘                         │
└─────────────────────────────────────────────────────────────────┘
```

**关键结论**：
- 终端用户、第三方开发者、三方开放平台都**无法直接访问**本系统
- 用户的请求全部经过应用层（再由应用层以 S2S 方式调用本系统）
- 三方开放平台的对接归认证服务，与本系统无直接关系
- 本系统对用户和第三方**完全透明**

---

## 二、关键设计决策

### 2.1 核心模型

- **用户 = 自然人**：登录主体，1 个用户对应 1 个自然人。
- **帐户 = 权益实体**：数据/资产/功能归属主体，**可独立存在**（可先建企业号后招人）。
- **成员关系 = 代理关系**：用户通过成员关系以帐户身份操作资产，1 个用户可同时代理 N 个帐户。

### 2.2 用户与帐户的关系

- 用户与个人帐户默认 1:1（创建用户时自动创建个人号）。
- 用户与企业帐户 N:N（通过成员关系表）。
- 同一用户在不同企业可担任不同角色。

### 2.3 角色（仅做标识，不做权限映射）

| 角色 | 类型 | 说明 |
|------|------|------|
| `owner` | 系统角色 | 帐户所有者，1 个企业号有且仅有 1 个 |
| `legal_person` | 系统角色 | 法人代表，1 个企业号有且仅有 1 个 |
| `member` | 系统角色 | 普通成员，多个 |
| `sales` / `finance` / `hr` / `support` 等 | 自定义角色 | 仅作业务标识，权限映射由权限服务负责 |

> 角色表只存名称和类型，**不存权限点**——权限服务通过 `account_id + user_id + role` 自行做映射。

### 2.4 实名

| 实名类型 | 主体 | 一次实名 | 不可撤销 | 可改字段 |
|---------|------|----------|----------|---------|
| 个人实名 | 用户 | 同身份证号不可重复 | 是 | ❌ 无（需重新申请） |
| 企业实名 | 帐户 | 同信用号不可重复 | 是（核心记录） | ✅ 法人 / 名称 / 经营范围 / 信用代码（极少见） |

**核心原则**：
- 实名**不可撤销**——一旦完成，实名记录永久保留
- **部分字段可改**——通过实名变更流程，保留完整历史
- 变更**有严格流程**——部分变更需双验，防止滥用

**联动规则**：
- 个人帐户可触发用户个人实名（绑定身份证号）。
- 已个人实名的用户创建个人号时，默认个人号已实名。
- 企业实名必须先有法人用户已个人实名。
- 企业实名字段变更的详细设计见 2.8。

### 2.5 个人号升级为企业号

> **用词说明**：参考钉钉/飞书/企业微信，行业内主推"升级"（Upgrade）而非"转换"（Convert）。本方案统一使用"升级"。

**核心语义**：
- **原地升级**：帐户 ID 不变，`type` 从 `personal` 改为 `enterprise`。
- **数据继承**：所有数据（成员、标签、地址、资产）原地归属企业号。
- **不可逆**：升级后无降级路径。

**前置条件**（校验失败则拒绝）：
- 帐户类型当前为 `personal`。
- 帐户未被冻结/注销。
- 操作人是该个人号的所有者。
- 已完成个人实名。

**升级动作**：
1. 修改 `account.type = 'enterprise'`。
2. 更新帐户名称（用户传入企业名）。
3. 新建 `enterprise_attr` 记录。
4. 写入 `account_change_log`（记录类型变更）。
5. 触发企业实名认证（升级后可异步完成）。

**用例**：

| 升级前 | 升级后 |
|--------|--------|
| 个人号"张三的小铺" | 企业号"张三科技有限公司" |
| type=personal | type=enterprise |
| 无 enterprise_attr | 有 enterprise_attr |
| 无企业实名 | 待企业实名 |
| 数据：相册 100 张 | 数据：相册 100 张（继承） |

**与原方案对比**：

| 维度 | 原方案（个人转企业） | 本方案（升级为企业号） |
|------|---------------------|----------------------|
| 动作 | 个人→企业 | 升级 |
| 个人号处理 | 保留 | 原地变企业号 |
| 资产处理 | 需资产转移 | 自动归属 |
| 复杂度 | 多步（建企业+转移） | 一步原子操作 |
| 可恢复性 | 理论可 | 不可 |

### 2.6 状态管理

| 实体 | 状态枚举 | 说明 |
|------|----------|------|
| 用户 | `active` / `frozen` / `cancelled` | 冻结=禁止登录；注销=软删除+脱敏 |
| 帐户 | `active` / `frozen` / `cancelled` | 同上 |
| 成员关系 | `pending` / `active` / `suspended` / `removed` / `rejected` | 见状态机 |
| 实名 | `none` / `verified` | 不可撤销 |

### 2.7 安全合规

- 身份证号、手机号、信用号**加密存储**（AES-256-GCM 或国密 SM4）。
- 加密字段配套**哈希索引**（SHA256）用于精确查找。
- 实名记录中的"过程数据"脱敏后存储，原始证件存对象存储 + 临时签名 URL。
- 敏感字段访问需独立权限校验 + 操作日志。
- **接口访问控制**（详见 1.5）：
  - 所有 API 仅允许 S2S 内部调用，**不暴露给终端用户和第三方**
  - S2S Token 由认证服务签发，含服务名 + 短过期时间，定期轮转
  - 用户身份通过 `X-User-Id` / `X-User-Roles` 头传递，**不依赖外部 JWT**
  - 敏感接口（解冻、强制移除、平台配置管理）需额外二次确认
- **传输与存储**：
  - 全链路 HTTPS（内网 mTLS）
  - 敏感字段加密列 + 哈希索引
  - `client_secret` 等密钥字段**只写不读**（写入后不回显）
- **审计**：
  - 所有关键操作写独立 audit 表（实名、升级、成员变更、平台配置、强制解冻）
  - 操作日志含 `operator_id` / `operator_ip` / `service_name` / `trace_id`
  - 日志保留期 ≥ 180 天
- **限流防滥用**：
  - 按服务实例限流（信任内网，宽松）
  - 批量操作（同步、导出）走独立端点 + 强校验 + 异步任务

### 2.8 企业实名变更

> 企业实名完成后，因业务变化（法人变更、改名、经营范围调整）需变更部分字段。**实名不可撤销，但部分字段可改**，变更走严格流程并保留完整历史。

#### 2.8.1 业务诉求

| 场景 | 频率 | 业务影响 |
|------|------|---------|
| 法人变更 | 中（原法人离职/股权变更） | 重大，需双验 |
| 企业名称变更 | 中（品牌调整、改名） | 重大，需审批 |
| 经营范围变更 | 高（业务调整） | 一般，需审批 |
| 信用代码变更 | 极低（机构调整） | 极重大，需客服后台 |

#### 2.8.2 可变更字段与规则

| 字段 | 可变更 | 审批流程 | 双验 | 历史保留 |
|------|--------|---------|------|---------|
| **法人** | ✅ | 需审批 | ✅ 新法人确认 | 完整历史 |
| **企业名称** | ✅ | 需审批 | ❌ | 完整历史 |
| **经营范围** | ✅ | 需审批 | ❌ | 完整历史 |
| **信用代码** | ⚠️ 极少见 | 需审批 + 客服后台 | ❌ | 完整历史 |
| **首次实名时间** | ❌ 不可改 | — | — | — |
| **实名记录 ID** | ❌ 不可改 | — | — | — |

#### 2.8.3 数据结构（版本化 + 历史保留）

```sql
-- account_real_name 增加版本控制字段
account_real_name
  account_id              BIGINT      PK
  legal_person_user_id    BIGINT
  credit_no_hash          CHAR(64)
  credit_no_encrypted     VARBINARY
  full_name               VARCHAR
  business_scope          TEXT
  verified_at             DATETIME    -- 首次实名时间（不可变）
  updated_at              DATETIME    -- 最近变更时间
  version                 INT         -- 版本号，从 1 开始
  is_current              TINYINT     -- 是否当前生效版本
  唯一索引: uk_credit_no_current (credit_no_hash, is_current=1)
  
-- 新增：实名变更历史表
account_real_name_change_log
  id                      BIGINT      PK
  account_id              BIGINT      FK→account.id
  change_type             VARCHAR     legal_person / full_name / credit_no / business_scope
  before_value            TEXT        脱敏 JSON
  after_value             TEXT        脱敏 JSON
  operator_id             BIGINT      申请人（用户ID）
  approver_id             BIGINT      审批人（客服/新法人）
  approval_status         VARCHAR     pending / approved / rejected
  approval_at             DATETIME
  reason                  VARCHAR
  attachments             TEXT        变更证明材料 JSON 数组
  created_at              DATETIME
  索引: idx_account_change (account_id, created_at)
```

**关键设计**：
- **版本化**：`account_real_name.version` 从 1 递增，每次变更 +1
- **当前生效**：`is_current=1` 的为当前版本，业务查询只用当前版本
- **历史可查**：`account_real_name_change_log` 保留全部变更记录
- **信用代码唯一**：`(credit_no_hash, is_current=1)` 唯一，旧版本 `is_current=0` 不占用唯一性
- **首次实名时间不变**：`verified_at` 记录第一次实名时间，永久保留

#### 2.8.4 法人变更流程（含双验）

```
企业所有者发起变更
       ↓
校验新法人已个人实名（必须）
       ↓
提交变更申请 + 证明材料
   POST /accounts/{id}/real-name/changes
       ↓
写入 account_real_name_change_log（status=pending）
       ↓
通知新法人（应用层负责触达）
       ↓
新法人确认同意（双验之一）
   POST /accounts/{id}/real-name/changes/{change_id}/confirm
       ↓
[可选] 旧法人确认（旧法人也需知情，双验之二）
       ↓
审批通过 → status=approved
       ↓
更新 account_real_name：
  - 旧记录 is_current=0, version=N
  - 新记录 is_current=1, version=N+1
       ↓
同步更新 enterprise_attr（如果是名称变更）
       ↓
通知所有企业成员
       ↓
变更完成
```

**双验规则**：
- **变更法人**：新法人确认（必须）+ 旧法人确认（推荐，强校验场景）
- **变更所有者**：旧所有者 + 新所有者 + 客服后台**三方确认**
- **变更名称/经营范围**：仅企业所有者申请 + 客服审批（无用户双验）

#### 2.8.5 重要约束

- **企业实名后必须立即更新成员关系**：如果新法人此前不是成员，需同时创建成员关系（角色=`legal_person`）
- **原法人处理**：原法人可保留成员关系（角色变更为 `member` 或保留 `legal_person` 直到新法人生效）；原法人如不再任职，按"移除成员"流程处理
- **名称变更同步**：变更 `account.name` 和 `enterprise_attr.name` 同步
- **不允许"清空实名"**：即使想"重新实名"也不行，只能走"变更"流程

#### 2.8.6 不在本系统实现的（边界外）

- ❌ 实际证件审核（人工/OCR 验证归业务层或第三方）
- ❌ 工商信息联网核查（归业务层或第三方接口）
- ❌ 证明材料 OCR 识别（归第三方服务）
- ❌ 通知触达（短信/邮件/站内信归通知服务）

本系统只负责：**变更申请、审批状态、双验记录、版本化存储、历史查询**。

---

## 三、数据结构

### 3.1 实体关系总览（ER 图）

> 展示核心表结构、主外键关系和所属域。

![ER图]

（图示说明）
- **蓝色域**（用户域）：user、user_phone、user_email、user_third_party_bind、user_real_name
- **紫色域**（帐户域）：account、account_address、enterprise_attr、account_real_name
- **琥珀色域**（成员关系域）：account_role、membership、membership_audit
- **灰色域**（标签/记录）：user_tag、account_tag、membership_tag、user_real_name_log、account_real_name_log
- **珊瑚色**（变更记录）：account_change_log

**核心关系**：
- `user` 1:N `user_phone` / `user_email` / `user_third_party_bind`
- `user` 1:1 `user_real_name`
- `user` 1:N `membership`（通过 user_id）
- `account` 1:N `membership`（通过 account_id）
- `account` 1:1 `enterprise_attr`（仅企业号）
- `account` 1:1 `account_real_name`
- `account_role` 1:N `membership`（通过 role_id）

### 3.2 用户域

```
user
  id              BIGINT      PK
  status          TINYINT     0=正常 1=冻结 2=注销
  default_account_id BIGINT   默认帐户 FK→account.id
  created_at      DATETIME
  updated_at      DATETIME
  is_deleted      TINYINT     软删除

user_phone
  id              BIGINT      PK
  user_id         BIGINT      FK→user.id
  phone_hash      CHAR(64)    SHA256，唯一索引
  phone_encrypted VARBINARY   AES 加密
  is_primary      TINYINT
  created_at      DATETIME

user_email
  id              BIGINT      PK
  user_id         BIGINT      FK→user.id
  email           VARCHAR     唯一索引
  is_primary      TINYINT
  created_at      DATETIME

user_third_party_bind
  id              BIGINT      PK
  user_id         BIGINT      FK→user.id
  platform_id     BIGINT      FK→third_party_platform.id
  third_party_uid VARCHAR
  created_at      DATETIME

third_party_platform
  id              BIGINT      PK
  platform_type   VARCHAR     wechat / qq / alipay / apple ...
  platform_name   VARCHAR
  platform_config TEXT        JSON

user_real_name
  user_id         BIGINT      PK, FK→user.id
  real_name       VARCHAR
  id_type         VARCHAR     0=身份证
  id_no_hash      CHAR(64)    唯一索引
  id_no_encrypted VARBINARY   AES 加密
  verified_at     DATETIME

user_real_name_log
  id              BIGINT      PK
  user_id         BIGINT      FK→user.id
  verified_at     DATETIME
  process_data    TEXT        脱敏后存储

user_tag
  id              BIGINT      PK
  user_id         BIGINT      FK→user.id
  tag_name        VARCHAR
  tag_value       VARCHAR
```

### 3.3 帐户域

```
account
  id              BIGINT      PK
  name            VARCHAR
  type            VARCHAR     personal / enterprise / [扩展: family, class]
  status          TINYINT     0=正常 1=冻结 2=注销
  created_at      DATETIME
  updated_at      DATETIME
  is_deleted      TINYINT

account_address
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  province        VARCHAR
  city            VARCHAR
  district        VARCHAR
  street          VARCHAR
  detail          VARCHAR
  postal_code     VARCHAR
  coordinate      VARCHAR     经纬度 JSON
  recipient       VARCHAR
  contact_phone   VARCHAR
  is_default      TINYINT

account_tag
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  tag_name        VARCHAR
  tag_value       VARCHAR

enterprise_attr
  account_id      BIGINT      PK, FK→account.id
  name            VARCHAR     企业名
  industry        VARCHAR
  province        VARCHAR
  city            VARCHAR

account_real_name（实名主表 - 版本化）
  account_id              BIGINT      PK, FK→account.id
  legal_person_user_id    BIGINT      FK→user.id
  credit_no_hash          CHAR(64)
  credit_no_encrypted     VARBINARY
  full_name               VARCHAR
  business_scope          TEXT
  verified_at             DATETIME    首次实名时间（不可变）
  updated_at              DATETIME    最近变更时间
  version                 INT         版本号，从 1 开始
  is_current              TINYINT     是否当前生效版本
  唯一索引: uk_credit_no_current (credit_no_hash, is_current)

account_real_name_log
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  verified_at     DATETIME
  process_data    TEXT

account_real_name_change_log（实名变更历史 - 详见 2.8）
  id                      BIGINT      PK
  account_id              BIGINT      FK→account.id
  change_type             VARCHAR     legal_person / full_name / credit_no / business_scope
  before_value            TEXT        脱敏 JSON
  after_value             TEXT        脱敏 JSON
  operator_id             BIGINT      申请人
  approver_id             BIGINT      审批人
  approval_status         VARCHAR     pending / approved / rejected
  approval_at             DATETIME
  reason                  VARCHAR
  attachments             TEXT        变更证明材料 JSON
  created_at              DATETIME
  索引: idx_account_change (account_id, created_at)

account_change_log
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  change_type     VARCHAR     type_upgrade / name_change / status_change / etc.
  before_value    TEXT        JSON
  after_value     TEXT        JSON
  operator_id     BIGINT      FK→user.id（系统操作则为 NULL）
  reason          VARCHAR
  created_at      DATETIME
```

### 3.4 成员关系域

```
account_role
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id（系统角色=全局 NULL）
  name            VARCHAR     owner / legal_person / member / sales / ...
  is_system       TINYINT     1=系统内置 0=自定义

membership
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  user_id         BIGINT      FK→user.id
  role_id         BIGINT      FK→account_role.id
  status          VARCHAR     pending / active / suspended / removed / rejected
  invited_by      BIGINT      FK→user.id
  joined_at       DATETIME    接受时间
  left_at         DATETIME    移除时间
  created_at      DATETIME
  唯一索引: (account_id, user_id, role_id, status='active')

membership_audit
  id              BIGINT      PK
  account_id      BIGINT      FK→account.id
  user_id         BIGINT      FK→user.id
  operator_id     BIGINT      FK→user.id
  action          VARCHAR     invite / accept / reject / remove / suspend / resume
  before_status   VARCHAR
  after_status    VARCHAR
  created_at      DATETIME

membership_tag
  id              BIGINT      PK
  membership_id   BIGINT      FK→membership.id
  tag_name        VARCHAR
  tag_value       VARCHAR
```

### 3.5 成员关系状态机

> 状态流转覆盖邀请、接受、暂停、移除、拒绝的完整生命周期。

**状态定义**：

| 状态 | 含义 | 终态 |
|------|------|------|
| `pending` | 已邀请待接受 | 否 |
| `active` | 正常 | 否 |
| `suspended` | 已暂停（可恢复） | 否 |
| `removed` | 已移除（所有者/法人操作） | ✅ |
| `rejected` | 已拒绝邀请 | ✅ |

**流转规则**：

| 起点 | 触发动作 | 终点 | 操作人 |
|------|---------|------|--------|
| — | invite | pending | 帐户所有者 |
| pending | accept | active | 被邀请用户 |
| pending | reject | rejected | 被邀请用户 |
| pending | cancel | removed | 邀请方 |
| active | suspend | suspended | 帐户所有者 |
| suspended | resume | active | 帐户所有者 |
| active | remove | removed | 帐户所有者 |
| active | leave | removed | 成员本人 |
| 任何 | force_remove | removed | 平台运营 |

**关键点**：
- `removed` 是终态（软删除），所有历史操作记录保留可追溯。
- 一个用户在同一帐户可有多个 `active` 关系（多角色）。
- 业务查询时 `WHERE status = 'active' AND is_deleted = 0`。

---

## 四、接口设计

### 4.1 接口命名规范

- 资源化：`/users`、`/accounts`、`/memberships`
- 动作子资源：`/accounts/{id}/upgrade-to-enterprise`
- HTTP 方法语义：GET 查询、POST 创建、PUT 更新、PATCH 部分更新、DELETE 删除

### 4.2 用户域接口

| 方法 | 路径 | 用途 |
|------|------|------|
| POST | /users | 创建用户（自动创建个人号） |
| GET | /users/{id} | 查询用户 |
| PATCH | /users/{id} | 更新用户基本信息 |
| POST | /users/{id}/phones | 绑定手机 |
| DELETE | /users/{id}/phones/{phone_id} | 解绑手机 |
| POST | /users/{id}/emails | 绑定邮箱 |
| DELETE | /users/{id}/emails/{email_id} | 解绑邮箱 |
| GET | /users/{id}/third-party-binds | 查询三方绑定 |
| POST | /users/{id}/third-party-binds | 绑定三方平台 |
| DELETE | /users/{id}/third-party-binds/{bind_id} | 解绑三方 |
| GET | /users/{id}/tags | 查询标签 |
| PUT | /users/{id}/tags | 设置标签 |
| DELETE | /users/{id}/tags/{name} | 删除标签 |
| GET | /users/{id}/accounts | 查询用户可用帐户列表 |
| GET | /users/{id}/default-account | 查询默认帐户 |
| PUT | /users/{id}/default-account | 设置默认帐户 |
| PATCH | /users/{id}/status | 冻结/解冻/注销用户 |

### 4.3 实名接口

| 方法 | 路径 | 用途 |
|------|------|------|
| POST | /users/{id}/real-name | 个人实名 |
| GET | /users/{id}/real-name | 查询个人实名 |
| GET | /users/{id}/real-name/logs | 实名记录 |
| POST | /accounts/{id}/real-name | 企业实名 |
| GET | /accounts/{id}/real-name | 查询企业实名（仅当前版本） |
| GET | /accounts/{id}/real-name/logs | 实名记录 |
| **POST** | **/accounts/{id}/real-name/changes** | **申请企业实名变更（详见 2.8）** |
| GET | /accounts/{id}/real-name/changes | 查询实名变更历史 |
| GET | /accounts/{id}/real-name/changes/{change_id} | 查询单个变更详情 |
| **POST** | **/accounts/{id}/real-name/changes/{change_id}/confirm** | **新法人/相关方确认（双验）** |
| **POST** | **/accounts/{id}/real-name/changes/{change_id}/approve** | **客服审批（仅 admin）** |
| **POST** | **/accounts/{id}/real-name/changes/{change_id}/reject** | **拒绝变更（仅 admin）** |

### 4.4 帐户域接口

| 方法 | 路径 | 用途 |
|------|------|------|
| POST | /accounts | 创建个人/企业帐户 |
| GET | /accounts/{id} | 查询帐户 |
| PATCH | /accounts/{id} | 更新帐户信息 |
| POST | /accounts/{id}/upgrade-to-enterprise | **升级为企业号** |
| PATCH | /accounts/{id}/status | 冻结/解冻/注销帐户 |
| GET | /accounts/{id}/change-logs | 查询变更记录 |
| GET | /accounts/{id}/addresses | 收件地址列表 |
| POST | /accounts/{id}/addresses | 新增收件地址 |
| PATCH | /accounts/{id}/addresses/{addr_id} | 修改地址 |
| DELETE | /accounts/{id}/addresses/{addr_id} | 删除地址 |
| GET | /accounts/{id}/tags | 标签查询 |
| PUT | /accounts/{id}/tags | 标签设置 |
| DELETE | /accounts/{id}/tags/{name} | 标签删除 |

### 4.5 成员关系域接口

| 方法 | 路径 | 用途 |
|------|------|------|
| POST | /accounts/{id}/roles | 创建自定义角色 |
| GET | /accounts/{id}/roles | 角色列表 |
| PATCH | /accounts/{id}/roles/{role_id} | 修改角色 |
| DELETE | /accounts/{id}/roles/{role_id} | 删除角色 |
| POST | /accounts/{id}/invitations | 邀请成员 |
| GET | /accounts/{id}/invitations | 待处理邀请 |
| POST | /invitations/{id}/accept | 接受邀请 |
| POST | /invitations/{id}/reject | 拒绝邀请 |
| GET | /accounts/{id}/members | 成员列表 |
| GET | /accounts/{id}/members/{user_id} | 成员详情 |
| PATCH | /accounts/{id}/members/{user_id}/role | 修改成员角色 |
| PATCH | /accounts/{id}/members/{user_id}/status | 暂停/恢复成员 |
| DELETE | /accounts/{id}/members/{user_id} | 移除成员 |
| POST | /accounts/{id}/members/{user_id}/leave | 成员主动退出 |
| GET | /accounts/{id}/members/{user_id}/audit | 成员审计日志 |
| GET | /memberships/{id}/tags | 关系标签 |
| PUT | /memberships/{id}/tags | 关系标签设置 |

### 4.6 升级流程

> 升级为企业号的完整链路：校验 → 改 type → 改名 → 补企业属性 → 触发实名 → 记录变更。

**流程步骤**：

1. **入口校验**（任一失败则拒绝）：
   - 帐户状态为 `active`
   - 帐户类型为 `personal`
   - 操作人是该个人号的所有者
   - 操作人已个人实名

2. **事务内执行**：
   ```
   BEGIN TRANSACTION
   
   UPDATE account SET type='enterprise', name=?, updated_at=NOW() WHERE id=?
   INSERT INTO enterprise_attr (account_id, name, ...) VALUES (?, ?, ...)
   INSERT INTO account_change_log (account_id, change_type='type_upgrade', 
     before_value='{"type":"personal"}', after_value='{"type":"enterprise"}',
     operator_id=?, reason='user_initiated')
   
   COMMIT
   ```

3. **事务后异步**：
   - 通知用户完成企业实名认证
   - 触发下游系统同步（新企业号事件）

**返回**：
```json
{
  "account_id": "ACC_001",
  "type": "enterprise",
  "name": "张三科技有限公司",
  "real_name_status": "pending",
  "next_step": "complete_enterprise_real_name"
}
```

---

## 五、典型用例：用户绑定抖音号

> 用一个真实业务场景，验证本系统的数据模型和接口是否能完整支持，并明确与其他服务的协作边界。

### 5.1 场景描述

**用户故事**：张三已经在平台创建了个人号（个人实名已完成），现在想绑定自己的抖音号到平台，以便后续在平台上管理抖音视频、查看抖音数据、或者用抖音号登录。

**核心诉求**：
- 平台记录"张三绑定了抖音号 X"
- 防止重复绑定（同一用户同一抖音号只能绑一次）
- 不同用户可以绑同一抖音号（如家庭共享）
- 同一用户可以绑多个平台（抖音 + 微信 + 小红书 ...）
- 解绑后能追溯历史绑定记录

### 5.2 数据模型支撑

三张表完整覆盖（业务表 + 平台字典 + 变更审计）：

```
third_party_platform（平台字典 - 仅业务标识，OAuth 细节归认证服务）
  id                  BIGINT      PK
  platform_type       VARCHAR     唯一，wechat/douyin/kuaishou/xiaohongshu/qq/apple/...
  platform_name       VARCHAR     抖音 / 微信 / 快手 / 小红书
  icon_url            VARCHAR     平台图标
  bind_count_limit    INT         单用户最大绑定数，默认 1
  sort_order          INT         前端展示顺序
  is_active           TINYINT     0=下架 1=上架
  platform_ext        TEXT        JSON，可选扩展位（认证服务等可自由使用）
  remark              VARCHAR
  created_at          DATETIME
  updated_at          DATETIME
  created_by          BIGINT      FK→user.id
  updated_by          BIGINT      FK→user.id
  唯一索引: uk_platform_type (platform_type)

user_third_party_bind（绑定关系）
  id                  BIGINT      PK
  user_id             BIGINT      FK→user.id
  platform_id         BIGINT      FK→third_party_platform.id
  third_party_uid     VARCHAR     抖音 openid
  third_party_unionid VARCHAR     抖音 unionid（可选）
  nickname            VARCHAR     抖音昵称（冗余，便于展示）
  avatar_url          VARCHAR     抖音头像
  extra               TEXT        JSON
    {
      "douyin_id": "抖音号",
      "follower_count": 1234,
      "verified": true
    }
  bound_at            DATETIME
  unbound_at          DATETIME    解绑时间（软删除标记）
  
  唯一索引: uk_user_platform_openid (user_id, platform_id, third_party_uid)

platform_audit_log（平台配置变更审计 - 强制留痕）
  id                  BIGINT      PK
  platform_id         BIGINT      FK→third_party_platform.id
  action              VARCHAR     create / update / activate / deactivate / delete
  before_value        TEXT        JSON（**仅业务字段，platform_ext 脱敏**）
  after_value         TEXT        JSON（**仅业务字段，platform_ext 脱敏**）
  operator_id         BIGINT      FK→user.id
  operator_ip         VARCHAR
  created_at          DATETIME
```

**关键设计要点**：

- **本系统对 OAuth 细节完全无知**：
  - ❌ 不存 `client_id` / `client_secret` / `oauth_url` / `scope` 等 OAuth 字段
  - ❌ 不读 `platform_ext` 内容
  - ❌ 不校验 `platform_ext` 内部结构
  - ✅ 仅透传：写入什么存什么，查询时原样返回

- **`platform_ext` 字段契约**：
  - 类型：JSON（TEXT 存储）
  - 必填：❌ 可空
  - 加密：❌ 本系统不加密（如需加密由调用方处理）
  - 内部结构：**本系统不定义**，由调用方（认证服务等）自行决定
  - 用途：给认证服务等留扩展口子，可塞 OAuth 配置 / 自定义元数据 / 任何东西
  - 认证服务**很可能不使用**——它可能用自己的配置中心，本系统对此一无所知也不关心

- **`bind_count_limit` 灵活控制**：抖音默认 1，微信公众号可调高

- **`platform_audit_log` 强制留痕**：所有平台配置变更都有可追溯记录
  - `before_value` / `after_value` 只记录业务字段
  - `platform_ext` 在审计中**脱敏**（仅记录 `has_platform_ext` 和大小）

- **认证服务**可以**选择**用本系统的 `platform_ext`，也可以**完全不用**
  - 用：调用管理 API 写入 `platform_ext`，本系统存着但不解读
  - 不用：认证服务用自己的配置中心，与本系统零耦合
  - 两种模式本系统无差别支持

**扩展新平台（以小红书为例）**：

```sql
-- 通过管理后台 API 调用，等价 SQL：
-- 场景 1：认证服务用本系统的 platform_ext
INSERT INTO third_party_platform (
  platform_type, platform_name, icon_url, bind_count_limit,
  is_active, platform_ext, created_by, updated_by
) VALUES (
  'xiaohongshu', '小红书', 'https://...', 1, 1,
  '{"client_id":"xhs_xxx","client_secret":"xhs_xxx","oauth_authorize":"https://..."}',
  <admin_user_id>, <admin_user_id>
);

-- 场景 2：认证服务完全独立，本系统只存业务标识
INSERT INTO third_party_platform (
  platform_type, platform_name, icon_url, bind_count_limit,
  is_active, created_by, updated_by
) VALUES (
  'xiaohongshu', '小红书', 'https://...', 1, 1,
  <admin_user_id>, <admin_user_id>
);
-- platform_ext 留 NULL，认证服务用自有配置中心
```

### 5.3 时序图：完整绑定流程

```
┌──────┐      ┌────────┐      ┌──────────┐      ┌────────┐
│ 用户 │      │ 应用层 │      │ 用户系统 │      │ 抖音   │
│      │      │        │      │(本服务)  │      │ 开放平台│
└──┬───┘      └───┬────┘      └────┬─────┘      └───┬────┘
   │ 1.点击绑定   │                 │                 │
   ├─────────────▶                 │                 │
   │              │ 2.查平台配置    │                 │
   │              ├────────────────▶                 │
   │              │◀──── 抖音 app_id/callback ───────┤
   │ 3.302 跳转抖音授权页           │                 │
   │◀──────────────────────────────┼─────────────────┤
   │ 4.抖音登录并授权               │                 │
   ├──────────────────────────────┼────────────────▶
   │ 5.抖音回调 code               │                 │
   │◀──────────────────────────────┼─────────────────┤
   │              │ 6.code 换 token │                 │
   │              ├───────────────────────────────────▶
   │              │◀───── access_token + openid ──────┤
   │              │ 7.写绑定关系    │                 │
   │              ├────────────────▶                 │
   │              │◀───── bind_id ──┤                 │
   │ 8.展示已绑定  │                 │                 │
   │◀─────────────┤                 │                 │
```

**本系统仅负责步骤 2 和 7**（绿色箭头）。OAuth 跳转、token 交换、用户信息拉取都归认证服务或三方 SDK。

**重要：用户不直接与本系统交互**。时序图中的"应用层"是**面向用户的 BFF/API Gateway**，所有用户请求先到应用层，再由应用层以 S2S 方式调用本系统。本系统对用户完全透明。

### 5.4 本系统提供的接口

按"职责分层"分两组：**业务 API**（只读，开放给应用层）和**管理 API**（CRUD，仅限管理员）。

#### 5.4.1 业务 API（仅限系统内部服务调用）

> 强调：本节所有 API 都属于 **B2B 内部接口**，调用方是应用层、认证服务、权限服务等系统内部服务，**不直接面向终端用户**（详见 1.5）。
> **关键：本系统不返回任何 OAuth 细节**（client_id / client_secret / URL / scope），这些归认证服务。

| 方法 | 路径 | 用途 | 本系统职责 | 主要调用方 |
|------|------|------|-----------|-----------|
| GET | /third-party-platforms | 查询可用平台列表（前端展示"可绑定的平台"） | ✅ 查 platform 表（仅业务字段） | 应用层 |
| GET | /third-party-platforms/{platform_type} | 查询平台详情 | ✅ 查 platform 表（仅业务字段） | 应用层 |
| GET | /users/{id}/third-party-binds | 查询用户已绑定的平台列表 | ✅ 查 bind 表 | 应用层 |
| **POST** | **/users/{id}/third-party-binds** | **创建绑定**（由认证服务回调，传入 openid） | ✅ 写 bind 表 | 认证服务 |
| GET | /users/{id}/third-party-binds/{bind_id} | 绑定详情 | ✅ 查 bind 表 | 应用层 |
| PATCH | /users/{id}/third-party-binds/{bind_id} | 更新昵称/头像/extra（同步抖音信息变更） | ✅ 改 bind 表 | 应用层 |
| DELETE | /users/{id}/third-party-binds/{bind_id} | 解绑（软删除，设 unbound_at） | ✅ 改 bind 表 | 应用层 |

**核心接口定义**：

```http
POST /users/{user_id}/third-party-binds
Content-Type: application/json
Authorization: Bearer <S2S service token>          ← 由认证服务签发的服务间凭证
X-Service-Name: auth-service                        ← 调用方服务名
X-Request-Id: 5f8a3b2c-...                          ← 链路追踪
X-User-Id: U_001                                    ← 操作主体（认证后的用户）
X-User-Roles: ["member"]                            ← 当前角色（由认证服务注入）

Request:
{
  "platform_type": "douyin",
  "third_party_uid": "抖音返回的 openid",
  "third_party_unionid": "可选",
  "nickname": "张三的抖音",
  "avatar_url": "https://p3-sign.douyinpic.com/...",
  "extra": {
    "douyin_id": "zhangsan888",
    "follower_count": 1234
  }
}

Response 201 Created:
{
  "bind_id": 10001,
  "user_id": "U_001",
  "platform": {
    "type": "douyin",
    "name": "抖音",
    "icon": "https://..."
  },
  "third_party_uid": "openid_xxx",
  "nickname": "张三的抖音",
  "avatar_url": "...",
  "bound_at": "2026-07-09T02:15:00Z"
}

Response 409 Conflict (重复绑定):
{
  "error": "ALREADY_BOUND",
  "message": "用户已绑定该抖音号",
  "existing_bind_id": 10001
}
```

```http
GET /third-party-platforms

Response 200 OK:
[
  {
    "id": 1001,
    "platform_type": "douyin",
    "platform_name": "抖音",
    "icon_url": "https://...",
    "is_active": true,
    "bind_count_limit": 1,
    "sort_order": 5
    // 不含 platform_ext
    // 不含任何 OAuth 细节
  },
  {
    "id": 1002,
    "platform_type": "wechat",
    "platform_name": "微信",
    "icon_url": "https://...",
    "is_active": true,
    "bind_count_limit": 3,    ← 微信公众号可绑多个
    "sort_order": 1
  }
]
```

> **注意：本系统不提供 `/public-config` 接口**。前端如果需要 client_id、URL、scope 等 OAuth 细节，应直接调用**认证服务**。本系统对此完全无知。

#### 5.4.2 管理 API（仅限运营后台内部调用）

> 强调：本节 API 仅供**运营管理后台**（也是系统内部服务）调用，**不面向终端用户**（详见 1.5）。
> 命名空间独立：`/admin/third-party-platforms`，需 `admin` 角色 + 二次校验。
> `platform_ext` 是**透传字段**：本系统存而不读、不解析、不校验。

| 方法 | 路径 | 用途 | 安全约束 |
|------|------|------|----------|
| GET | /admin/third-party-platforms | 平台列表（仅业务字段） | 仅 admin |
| GET | /admin/third-party-platforms/{id} | 平台详情（仅业务字段） | 仅 admin |
| **POST** | **/admin/third-party-platforms** | **新增平台** | 仅 admin，写 audit |
| PATCH | /admin/third-party-platforms/{id} | 更新平台配置 | 仅 admin，写 audit |
| PATCH | /admin/third-party-platforms/{id}/status | 上架/下架 | 仅 admin，写 audit |
| DELETE | /admin/third-party-platforms/{id} | 软删除平台（慎用，影响所有绑定） | 仅 admin + 二次确认 |
| GET | /admin/third-party-platforms/{id}/audit-logs | 平台变更审计日志 | 仅 admin |

**新增平台接口定义**：

```http
POST /admin/third-party-platforms
Content-Type: application/json
Authorization: Bearer <Admin S2S token>            ← 管理员服务间凭证
X-Service-Name: ops-console                         ← 调用方为运营后台
X-Operator-Id: admin_U_001                          ← 操作人（管理员）
X-Request-Id: 5f8a3b2c-...                          ← 链路追踪
X-Second-Factor: <TOTP / 短信验证码>                 ← 二次校验

Request:
{
  "platform_type": "xiaohongshu",
  "platform_name": "小红书",
  "icon_url": "https://...",
  "bind_count_limit": 1,
  "sort_order": 5,
  "platform_ext": {                          ← 可选透传，认证服务可用可不用
    "client_id": "xhs_app_xxx",
    "client_secret": "xhs_secret_xxx",
    "oauth_authorize": "https://...",
    "scope": "user_info,note.list"
    // 内部结构由调用方决定，本系统不读
  },
  "remark": "首次接入"
}

Response 201 Created:
{
  "id": 1001,
  "platform_type": "xiaohongshu",
  "platform_name": "小红书",
  "icon_url": "https://...",
  "bind_count_limit": 1,
  "sort_order": 5,
  "is_active": true,
  "has_platform_ext": true,                  ← 仅标记存在，不返回内容
  "platform_ext_size": 256,                  ← 字节数（审计用）
  "remark": "首次接入",
  "created_at": "2026-07-09T02:20:00Z",
  "created_by": "admin_U_001"
}
```

```http
GET /admin/third-party-platforms/{id}

Response 200 OK:
{
  "id": 1001,
  "platform_type": "xiaohongshu",
  "platform_name": "小红书",
  "icon_url": "https://...",
  "bind_count_limit": 1,
  "sort_order": 5,
  "is_active": true,
  "has_platform_ext": true,
  "platform_ext_size": 256,
  "remark": "首次接入",
  "created_at": "2026-07-09T02:20:00Z",
  "created_by": "admin_U_001"
  // 不返回 platform_ext 明文
  // OAuth 细节归认证服务管理
}
```

**`platform_ext` 字段契约**：
- ✅ 写入时接受任意 JSON 内容
- ✅ 存储时原样保存
- ❌ 读取时不返回明文（仅返回 `has_platform_ext` / `platform_ext_size`）
- ❌ 本系统不解析、不校验、不依赖其内容
- 调用方约定：调用方（如认证服务）自己负责管理 OAuth 配置，本系统不参与

**为什么管理 API 不放业务 API 里**：
- `platform_ext` 可能含敏感 OAuth 配置（client_secret 等）
- 业务方不需要知道平台配置，**只关心平台是否可用、能不能绑**
- 新增/修改平台是**低频高敏**操作，应走独立管理后台

**审计日志记录**：
- `before_value` / `after_value` 只记录业务字段变化
- `platform_ext` 的变化在审计中**脱敏**（仅记录 `has_platform_ext` 和大小变更）

#### 5.4.3 业务 API vs 管理 API 对比

| 维度 | 业务 API | 管理 API |
|------|---------|---------|
| 路径前缀 | `/third-party-platforms` | `/admin/third-party-platforms` |
| 谁可访问 | 应用层（通过 S2S） | 仅 admin 角色 |
| 包含 secret | ❌ 绝不返回 | ❌ 脱敏（`***` 或 `has_secret: true`） |
| 操作类型 | 只读（GET） | 完整 CRUD |
| 审计 | 通用业务日志 | `platform_audit_log`（专表，强制） |
| 频率 | 高（每次绑定流程查） | 低（仅运营/开通时） |

### 5.5 边界划分：哪些事本系统不做

| 步骤 | 系统 | 说明 |
|------|------|------|
| 1. 跳转抖音授权页 | 认证服务 / 三方 SDK | 调 `oauth_authorize` 拼 URL |
| 2. 抖音回调 code | 认证服务 | 接收 code，验签 |
| 3. code 换 access_token | 认证服务 | 调 `oauth_token` 接口 |
| 4. 用 token 拉取用户信息 | 认证服务 | 调 `user_info` 接口 |
| 5. **写绑定记录** | **本系统** | **POST /users/{id}/third-party-binds** |
| 6. 业务用 token 调抖音 API | 业务服务 | 拉视频列表、发视频等 |

**关键原则**：**本系统只存"绑定关系"，不存 access_token**。如果业务需要持续调抖音 API，access_token 由认证服务管理（业务服务通过 RPC/S2S 调用认证服务获取 token）。

如未来需在本系统存 token（减少跨服务调用），可扩展字段：
```sql
ALTER TABLE user_third_party_bind ADD COLUMN
  access_token_encrypted VARBINARY,    -- AES 加密
  refresh_token_encrypted VARBINARY,
  token_expires_at DATETIME;
```

**关于三方平台配置管理（核心边界）**：

**本系统对 OAuth 细节完全无知**：
- ❌ 不存 `client_id` / `client_secret` / `oauth_url` / `scope` 等 OAuth 字段
- ❌ 不读 `platform_ext` 内容、不解析、不校验
- ✅ 仅透传：写入什么存什么，查询时不返回明文

**`platform_ext` 字段的真正用途**：
- 是个**可选扩展位**（TEXT JSON）
- 认证服务**可以选择**用，也可以**完全不用**
- 本系统对此**毫不知情、毫不在意**
- 即使认证服务不用，平台字典也能正常工作

**典型协作模式**：

| 模式 | 认证服务如何用 | 本系统做什么 |
|------|---------------|------------|
| **A. 认证服务用本系统 platform_ext** | 调管理 API 写入 OAuth 配置，存本系统 | 透传存储，不读不解析 |
| **B. 认证服务完全独立** | 用自己的配置中心管 OAuth | 只存业务标识，不管 OAuth |

两种模式**无差别支持**——本系统不偏向任何一种。

**安全设计**：
- 业务 API（`/third-party-platforms`）只返回业务标识字段
- 管理 API（`/admin/third-party-platforms`）用 `has_platform_ext` / `platform_ext_size` 标记存在，不返回明文
- `platform_ext` 内容完全不暴露给任何调用方
- 所有管理操作写 `platform_audit_log`，审计中 `platform_ext` 脱敏（仅记录大小变更）

**给前端/调用方的指引**：
- 需要平台基本信息（名称、图标、是否可用）→ 调本系统 `GET /third-party-platforms`
- 需要 OAuth 细节（client_id、URL、scope）→ 直接调**认证服务**（不在本系统）
- 需要"可绑定平台列表" → 调本系统，返回结构干净
- 需要发起绑定 → 应用层/前端调认证服务走 OAuth 流程，认证服务回调本系统写绑定

### 5.6 业务规则

| 规则 | 实现 |
|------|------|
| 同一用户同一平台同一 openid 不可重复绑定 | 唯一索引 `uk_user_platform_openid` |
| 同一用户可绑多个平台 | 无跨平台唯一约束 |
| 不同用户可绑同一抖音号 | 无跨用户唯一约束 |
| 同一用户同一平台可绑多个 openid（多账号） | 允许，业务侧按需展示 |
| 解绑后允许重新绑定 | DELETE 仅软删除，置 `unbound_at`；新建绑定需校验 `is_bound` 状态 |
| 用户注销时清理绑定 | `user.is_deleted=1` 级联软删除 bind 记录 |
| 平台下架后禁止新绑定 | 绑定时校验 `platform.is_active=1` |

### 5.7 用例的验证结论

| 诉求 | 本系统能否满足 |
|------|--------------|
| 记录"哪个用户绑了哪个抖音号" | ✅ user_third_party_bind 表 |
| 防止重复绑定 | ✅ 唯一索引 |
| 不同用户绑同抖音号 | ✅ 无跨用户唯一约束 |
| 同用户绑多平台 | ✅ 无跨平台唯一约束 |
| 解绑后追溯 | ✅ 软删除 + unbound_at |
| 查询"我绑了哪些平台" | ✅ GET /users/{id}/third-party-binds |
| 平台上下架管理 | ✅ platform.is_active（通过管理 API） |
| 扩展新平台（快手/小红书...） | ✅ 管理 API POST /admin/third-party-platforms |
| 平台配置变更可追溯 | ✅ platform_audit_log 强制留痕 |
| client_secret 安全 | ✅ AES 加密 + 只写不读 + 业务 API 不暴露 |

**结论**：本系统的数据模型和接口**完整支持**用户绑定抖音号这一用例，且对扩展到任意三方平台（快手/小红书/B站/微信公众号...）友好。OAuth 流程归认证服务，token 管理归认证服务，本系统专注"绑定关系"这一窄边界。

---

## 六、与原方案对比

| # | 原方案 | 本方案 | 理由 |
|---|--------|--------|------|
| 1 | 角色表含权限定义 | 角色只做标识，权限归权限服务 | 边界清晰：用户系统不耦合权限模型 |
| 2 | 独立的"用户中台"概念 | `iam4j-identity`（用户系统服务） | 去掉"中台"概念，明确为 IAM 套件中的身份模块 |
| 3 | 个人转企业=资产转移 | **个人号升级企业号**（原地 type 变更） | 简化流程，避免新建+转移两步 |
| 4 | 缺帐户上下文机制 | 提供"默认帐户"字段 | 当前帐户由应用层维护，用户系统只给"默认" |
| 5 | 缺状态字段 | 全表补 status/created_at/updated_at/is_deleted | 中台基础设施要求 |
| 6 | 成员关系无状态 | 5 态状态机 | 覆盖完整生命周期 |
| 7 | 实名记录无脱敏说明 | 实名过程数据脱敏存储 | 个人信息保护法合规 |
| 8 | owner_id 字段冗余 | 移除，统一从 membership 推导 | 避免数据不一致 |
| 9 | **企业实名不可变** | **实名核心记录不可变 + 部分字段可改**（含双验） | 法人变更/改名是高频业务诉求 |
| 10 | API 面向用户/混合 | **API 仅 S2S 内部**，对用户透明 | 边界清晰、安全性高 |

---

## 七、改进优先级建议

| 优先级 | 事项 | 理由 |
|--------|------|------|
| **P0 立即** | 用户/帐户/成员关系 3 个核心表上线 | 业务最小闭环 |
| **P0 立即** | 全表加 status、created_at、updated_at、is_deleted | 不加后期迁移成本极高 |
| **P0 立即** | 敏感字段加密方案（手机/身份证/信用号） | 合规底线 |
| **P0 立即** | **企业实名变更功能**（2.8，含双验） | 法人离职/企业改名是高频业务诉求 |
| **P1 尽快** | 成员关系状态机 + audit 表 | 覆盖完整生命周期 |
| **P1 尽快** | 个人号升级企业号流程 | 核心业务路径 |
| **P1 尽快** | account_change_log 变更记录 | 可追溯、可恢复 |
| **P2 中期** | 实名过程数据脱敏存储方案 | 长期合规 |
| **P2 中期** | 数据删除/导出接口 | 个人信息保护法要求 |
| **P3 后续** | 角色/标签清理优化 | 数据一致性优化 |

---

## 八、总结

本方案对原"用户中台"做了三层简化：

1. **定位简化**：去掉"中台"概念，明确为 `iam4j-identity`，专注身份数据管理。
2. **边界简化**：移出权限、认证、会话三个领域，让本服务只关心"用户是谁、属于哪个帐户"。
3. **流程简化**：将"个人转企业"简化为"原地升级"，单步原子操作。

**核心特点**：
- **解耦**：与权限/认证完全解耦，权限服务可以从简单 RBAC 演进到 ABAC/Policy 都不影响本服务。
- **可扩展**：帐户类型可横向扩展（家庭/班级等），角色可自定义。
- **可审计**：所有关键操作（实名、升级、成员变更、状态变更、企业实名变更）都有独立记录。
- **可合规**：敏感信息加密、实名过程脱敏、变更留痕、软删除。
- **对内不对外**：所有 API 是 S2B 内部接口，终端用户和第三方不直接接触本系统。

**系统边界（做什么 / 不做什么）**：

| 在边界内（做） | 不在边界内（不做） |
|--------------|-----------------|
| 用户/帐户/成员关系管理 | ❌ 身份认证（归认证服务） |
| 实名（个人 + 企业） | ❌ 权限控制（归权限服务） |
| 企业实名变更（双验） | ❌ 会话管理（归应用层） |
| 个人号升级企业号 | ❌ 组织树 / 集团-分公司（归应用层） |
| 三方平台绑定 | ❌ 账户合并 / 拆分 / 转让 |
| 标签管理 | ❌ 跨账户数据共享 |
| 默认帐户 | ❌ 实际证件审核（归业务层/第三方） |
| 变更审计 | ❌ 通知触达（短信/邮件/站内信） |

后续实施时建议按优先级 P0 → P1 → P2 推进，每阶段输出可独立使用的接口，便于并行开发。
