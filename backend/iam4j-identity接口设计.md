# iam4j-identity 接口设计文档

> **项目**：iam4j-identity（用户系统服务）
> **Maven GroupId**：`com.fun.commons.iam4j`
> **版本**：v1.1.0
> **状态**：已定稿（71 API 详细契约）
> **创建日期**：2026-07-09
> **更新日期**：2026-07-11（v1.1.0 — 补全 71 API 详细契约到 §10）
> **API Owner**：架构组
> **契约维护**：Apifox / OpenAPI 3.0
> **关联文档**：`iam4j-identity-业务设计.md`、`iam4j-identity数据库设计.md`、`iam4j项目技术方案-技术栈.md`

---

## 修订历史

| 版本 | 日期 | 修改人 | 变更说明 |
|------|------|--------|---------|
| v1.0.0 | 2026-07-09 | 架构组 | 初始版本，覆盖用户/账户/成员/实名/三方平台全量接口 |
| v1.1.0 | 2026-07-11 | 架构组 | 补全 71 API 详细契约到 §10（每 API 9 字段：路径/方法/请求/响应/错误码/鉴权/限流/幂等/审计） |
| v1.5.0 | 2026-08-27 | 架构组 | 新增 §3.7 认证/统计/审计域（AUTH-001/STAT-001/AUDIT-001）；AUTH-001 升级为操作员凭证体系（**Breaking**：请求体 roles 失效，响应新增 operator_name）；MEMB-021 增加 updatedSince 增量游标；平台接入凭证 PLAT-008~011（V8 `iami_platform_credential`，secret 仅签发/轮换返回一次） |
| v1.5.2 | 2026-08-28 | 架构组 | 新增 API-USER-020 手机号解析用户（邀请场景）；前端 CI（verify + Playwright 全量） |
| v1.6.0 | 2026-08-29 | 架构组 | 事件外发域 EVT-001/002（事务性发件箱 + HMAC 签名 Webhook + 退避重试）；留存匿名化 RETENTION（默认关）；OpenAPI 文档启用（knife4j） |

---

## 一、总体说明

### 1.1 协议与域名

| 项 | 说明 |
|---|---|
| 协议 | HTTPS |
| URL 前缀 | `/v1/`（强制版本前缀） |
| 请求格式 | `application/json; charset=utf-8` |
| 响应格式 | `application/json; charset=utf-8` |
| 字符集 | UTF-8 |
| 字段命名 | snake_case（URL 参数 / Body 字段）；URL 资源段 kebab-case |

### 1.2 接口调用方模型（对内不对外）

> 本系统所有 API 都是 **B2B 内部接口**（S2S），**不直接面向终端用户和第三方**。

| 调用方 | 鉴权方式 | 说明 |
|--------|---------|------|
| 应用层服务 | S2S Token + 服务名白名单 | 业务场景调用 |
| 认证服务 | S2S Token + mTLS | 登录验证、OAuth 回调 |
| 权限服务 | S2S Token + 内网 IP 白名单 | 读取账户/角色数据 |
| 运营管理后台 | Admin S2S Token + 二次校验 | 平台配置、审计查询 |

### 1.3 通用 Header

**请求 Header**（调用方必传）：

| Header | 必填 | 说明 |
|--------|------|------|
| Authorization | 是 | `Bearer <S2S service token>` |
| X-Service-Name | 是 | 调用方服务名（如 `order-service`） |
| X-Request-Id | 否 | 请求 ID（不传则服务端生成） |
| X-User-Id | 否 | 操作主体用户 ID（认证后注入） |
| X-User-Roles | 否 | 当前角色 JSON 数组（由认证服务注入） |
| Idempotency-Key | 写操作必传 | UUID v4，防重复提交，48h 保留 |
| X-Trace-Id | 否 | 链路追踪 ID（不传则生成） |

**响应 Header**（服务端必返）：

| Header | 必返 | 说明 |
|--------|------|------|
| X-Trace-Id | 是 | 链路追踪 ID |
| X-RateLimit-Remaining | 否 | 剩余配额 |

### 1.4 响应信封（6 字段必返）

**成功响应**（HTTP 200）：
```json
{
  "code": 0,
  "message": "success",
  "data": { ... },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

**失败响应**（HTTP 200，data=null）：
```json
{
  "code": 10100,
  "message": "请求参数错误",
  "data": null,
  "error": [
    { "field": "nickname", "code": "REQUIRED_MISSING", "message": "昵称不能为空", "value": null }
  ],
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

**铁律**：
- 业务异常统一 HTTP 200，`code` 决定结果
- 失败时 `data` 必须 `null`（唯一例外 10700 部分成功）
- ID 与金额必须 String（雪花 ID 一律 String）
- `trace_id` 双通道：body 必返 + 响应头 `X-Trace-Id` 必返

---

## 二、资源建模

### 2.1 核心资源

| 资源 | URL 路径 | 说明 |
|------|---------|------|
| 用户 | `/v1/users` | 自然人身份 |
| 用户手机 | `/v1/users/{user_id}/phones` | 用户绑定手机（1:N） |
| 用户邮箱 | `/v1/users/{user_id}/emails` | 用户绑定邮箱（1:N） |
| 三方绑定 | `/v1/users/{user_id}/third-party-binds` | 三方平台绑定关系 |
| 用户标签 | `/v1/users/{user_id}/tags` | 用户标签 |
| 用户实名 | `/v1/users/{user_id}/real-name` | 个人实名（1:1） |
| 账户 | `/v1/accounts` | 权益主体 |
| 账户地址 | `/v1/accounts/{account_id}/addresses` | 收件地址（1:N） |
| 账户标签 | `/v1/accounts/{account_id}/tags` | 账户标签 |
| 账户实名 | `/v1/accounts/{account_id}/real-name` | 企业实名（1:1 版本化） |
| 账户变更 | `/v1/accounts/{account_id}/change-logs` | 变更记录 |
| 角色 | `/v1/accounts/{account_id}/roles` | 账户角色 |
| 成员关系 | `/v1/accounts/{account_id}/members` | 成员关系 |
| 邀请 | `/v1/accounts/{account_id}/invitations` | 成员邀请 |
| 三方平台 | `/v1/third-party-platforms` | 平台字典（业务标识） |
| 平台管理 | `/v1/admin/third-party-platforms` | 平台管理（admin） |

### 2.2 资源关系

```
User ──1:N── Phone
 ├──1:N── Email
 ├──1:N── ThirdPartyBind ──N:1── Platform
 ├──1:1── UserRealName
 ├──1:N── Tag
 └──1:N── Membership ──N:1── Account
                                    ├──1:N── Address
                                    ├──1:N── Tag
                                    ├──1:1── EnterpriseAttr (仅企业)
                                    ├──1:1── AccountRealName (版本化)
                                    ├──1:N── Role
                                    └──1:N── ChangeLog
```

---

## 三、接口清单

### 3.1 用户域（17 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 1 | API-USER-001 | /v1/users | POST | 创建用户（自动创建个人号） | S2S | 应用层 |
| 2 | API-USER-002 | /v1/users/{user_id} | GET | 查询用户 | S2S | 应用层 |
| 3 | API-USER-003 | /v1/users/{user_id} | PATCH | 更新用户基本信息 | S2S | 应用层 |
| 4 | API-USER-004 | /v1/users/{user_id}/phones | POST | 绑定手机 | S2S | 应用层 |
| 5 | API-USER-005 | /v1/users/{user_id}/phones/{phone_id} | DELETE | 解绑手机 | S2S | 应用层 |
| 6 | API-USER-006 | /v1/users/{user_id}/emails | POST | 绑定邮箱 | S2S | 应用层 |
| 7 | API-USER-007 | /v1/users/{user_id}/emails/{email_id} | DELETE | 解绑邮箱 | S2S | 应用层 |
| 8 | API-USER-008 | /v1/users/{user_id}/third-party-binds | GET | 查询三方绑定 | S2S | 应用层 |
| 9 | API-USER-009 | /v1/users/{user_id}/third-party-binds | POST | 绑定三方平台 | S2S | 认证服务 |
| 10 | API-USER-010 | /v1/users/{user_id}/third-party-binds/{bind_id} | DELETE | 解绑三方 | S2S | 应用层 |
| 11 | API-USER-011 | /v1/users/{user_id}/tags | GET | 查询标签 | S2S | 应用层 |
| 12 | API-USER-012 | /v1/users/{user_id}/tags | PUT | 设置标签 | S2S | 应用层 |
| 13 | API-USER-013 | /v1/users/{user_id}/tags/{tag_name} | DELETE | 删除标签 | S2S | 应用层 |
| 14 | API-USER-014 | /v1/users/{user_id}/accounts | GET | 查询可用账户列表 | S2S | 应用层 |
| 15 | API-USER-015 | /v1/users/{user_id}/default-account | GET | 查询默认账户 | S2S | 应用层 |
| 16 | API-USER-016 | /v1/users/{user_id}/default-account | PUT | 设置默认账户 | S2S | 应用层 |
| 17 | API-USER-017 | /v1/users/{user_id}/status | PATCH | 冻结/解冻/注销 | S2S | 运营后台 |

### 3.2 实名域（12 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 18 | API-REAL-001 | /v1/users/{user_id}/real-name | POST | 个人实名 | S2S | 应用层 |
| 19 | API-REAL-002 | /v1/users/{user_id}/real-name | GET | 查询个人实名 | S2S | 应用层 |
| 20 | API-REAL-003 | /v1/users/{user_id}/real-name/logs | GET | 实名记录 | S2S | 应用层 |
| 21 | API-REAL-004 | /v1/accounts/{account_id}/real-name | POST | 企业实名 | S2S | 应用层 |
| 22 | API-REAL-005 | /v1/accounts/{account_id}/real-name | GET | 查询企业实名 | S2S | 应用层 |
| 23 | API-REAL-006 | /v1/accounts/{account_id}/real-name/logs | GET | 实名记录 | S2S | 应用层 |
| 24 | API-REAL-007 | /v1/accounts/{account_id}/real-name/changes | POST | 申请实名变更 | S2S | 应用层 |
| 25 | API-REAL-008 | /v1/accounts/{account_id}/real-name/changes | GET | 变更历史 | S2S | 应用层 |
| 26 | API-REAL-009 | /v1/accounts/{account_id}/real-name/changes/{change_id} | GET | 变更详情 | S2S | 应用层 |
| 27 | API-REAL-010 | .../changes/{change_id}/confirm | POST | 双验确认 | S2S | 认证服务 |
| 28 | API-REAL-011 | .../changes/{change_id}/approve | POST | 审批通过 | Admin S2S | 运营后台 |
| 29 | API-REAL-012 | .../changes/{change_id}/reject | POST | 拒绝变更 | Admin S2S | 运营后台 |

### 3.3 账户域（12 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 30 | API-ACCT-001 | /v1/accounts | POST | 创建账户 | S2S | 应用层 |
| 31 | API-ACCT-002 | /v1/accounts/{account_id} | GET | 查询账户 | S2S | 应用层 |
| 32 | API-ACCT-003 | /v1/accounts/{account_id} | PATCH | 更新账户 | S2S | 应用层 |
| 33 | API-ACCT-004 | /v1/accounts/{account_id}/upgrade-to-enterprise | POST | 升级为企业号 | S2S | 应用层 |
| 34 | API-ACCT-005 | /v1/accounts/{account_id}/status | PATCH | 冻结/解冻/注销 | S2S | 运营后台 |
| 35 | API-ACCT-006 | /v1/accounts/{account_id}/change-logs | GET | 变更记录 | S2S | 应用层 |
| 36 | API-ACCT-007 | /v1/accounts/{account_id}/addresses | GET | 地址列表 | S2S | 应用层 |
| 37 | API-ACCT-008 | /v1/accounts/{account_id}/addresses | POST | 新增地址 | S2S | 应用层 |
| 38 | API-ACCT-009 | /v1/accounts/{account_id}/addresses/{address_id} | PATCH | 修改地址 | S2S | 应用层 |
| 39 | API-ACCT-010 | /v1/accounts/{account_id}/addresses/{address_id} | DELETE | 删除地址 | S2S | 应用层 |
| 40 | API-ACCT-011 | /v1/accounts/{account_id}/tags | GET | 标签查询 | S2S | 应用层 |
| 41 | API-ACCT-012 | /v1/accounts/{account_id}/tags | PUT | 标签设置 | S2S | 应用层 |

### 3.4 成员关系域（17 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 42 | API-MEMB-001 | /v1/accounts/{account_id}/roles | POST | 创建角色 | S2S | 应用层 |
| 43 | API-MEMB-002 | /v1/accounts/{account_id}/roles | GET | 角色列表 | S2S | 应用层 |
| 44 | API-MEMB-003 | /v1/accounts/{account_id}/roles/{role_id} | PATCH | 修改角色 | S2S | 应用层 |
| 45 | API-MEMB-004 | /v1/accounts/{account_id}/roles/{role_id} | DELETE | 删除角色 | S2S | 应用层 |
| 46 | API-MEMB-005 | /v1/accounts/{account_id}/invitations | POST | 邀请成员 | S2S | 应用层 |
| 47 | API-MEMB-006 | /v1/accounts/{account_id}/invitations | GET | 待处理邀请 | S2S | 应用层 |
| 48 | API-MEMB-007 | /v1/invitations/{invitation_id}/accept | POST | 接受邀请 | S2S | 应用层 |
| 49 | API-MEMB-008 | /v1/invitations/{invitation_id}/reject | POST | 拒绝邀请 | S2S | 应用层 |
| 50 | API-MEMB-009 | /v1/accounts/{account_id}/members | GET | 成员列表 | S2S | 应用层 |
| 51 | API-MEMB-010 | /v1/accounts/{account_id}/members/{user_id} | GET | 成员详情 | S2S | 应用层 |
| 52 | API-MEMB-011 | /v1/accounts/{account_id}/members/{user_id}/role | PATCH | 修改角色 | S2S | 应用层 |
| 53 | API-MEMB-012 | /v1/accounts/{account_id}/members/{user_id}/status | PATCH | 暂停/恢复 | S2S | 应用层 |
| 54 | API-MEMB-013 | /v1/accounts/{account_id}/members/{user_id} | DELETE | 移除成员 | S2S | 应用层 |
| 55 | API-MEMB-014 | /v1/accounts/{account_id}/members/{user_id}/leave | POST | 成员退出 | S2S | 应用层 |
| 56 | API-MEMB-015 | /v1/accounts/{account_id}/members/{user_id}/audit | GET | 审计日志 | S2S | 应用层 |
| 57 | API-MEMB-016 | /v1/memberships/{membership_id}/tags | GET | 关系标签 | S2S | 应用层 |
| 58 | API-MEMB-017 | /v1/memberships/{membership_id}/tags | PUT | 设置关系标签 | S2S | 应用层 |

### 3.5 三方平台域（7 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 59 | API-PLAT-001 | /v1/third-party-platforms | GET | 平台列表（业务标识） | S2S | 应用层 |
| 60 | API-PLAT-002 | /v1/third-party-platforms/{platform_type} | GET | 平台详情 | S2S | 应用层 |
| 61 | API-PLAT-003 | /v1/admin/third-party-platforms | GET | 平台列表（管理） | Admin S2S | 运营后台 |
| 62 | API-PLAT-004 | /v1/admin/third-party-platforms | POST | 新增平台 | Admin S2S | 运营后台 |
| 63 | API-PLAT-005 | /v1/admin/third-party-platforms/{platform_id} | PATCH | 更新平台 | Admin S2S | 运营后台 |
| 64 | API-PLAT-006 | /v1/admin/third-party-platforms/{platform_id}/status | PATCH | 上架/下架 | Admin S2S | 运营后台 |
| 65 | API-PLAT-007 | /v1/admin/third-party-platforms/{platform_id}/audit-logs | GET | 审计日志 | Admin S2S | 运营后台 |
| 75 | API-PLAT-008 | /v1/admin/third-party-platforms/{platform_id}/credentials | GET | 接入凭证列表（不含 secret） | Admin S2S | 运营后台 |
| 76 | API-PLAT-009 | /v1/admin/third-party-platforms/{platform_id}/credentials | POST | 签发凭证（已有 ACTIVE 抛 10402；明文 secret 仅此返回一次） | Admin S2S | 运营后台 |
| 77 | API-PLAT-010 | /v1/admin/third-party-platforms/credentials/{credential_id}/rotate | POST | 轮换（吊销旧 + 新签，rotated_from_id 链） | Admin S2S | 运营后台 |
| 78 | API-PLAT-011 | /v1/admin/third-party-platforms/credentials/{credential_id}/revoke | POST | 吊销（重复吊销抛 10402） | Admin S2S | 运营后台 |

### 3.6 P0 业务增强域（6 个）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 66 | API-USER-018 | /v1/users/merge | POST | 用户合并（source 吸入 target） | Admin S2S | 运营后台 |
| 67 | API-USER-019 | /v1/users/{user_id}/real-name/status | GET | 实名状态查询（布尔验证，不返回敏感信息） | S2S | 应用层 |
| 68 | API-MEMB-018 | /v1/accounts/{account_id}/members/batch-import | POST | 批量导入成员（按手机号匹配） | S2S | 应用层 |
| 69 | API-MEMB-019 | /v1/accounts/{account_id}/members/batch-remove | POST | 批量移除成员 | S2S | 应用层 |
| 70 | API-MEMB-020 | /v1/accounts/{account_id}/members/batch-role | PATCH | 批量修改成员角色 | S2S | 应用层 |
| 71 | API-MEMB-021 | /v1/accounts/{account_id}/members/batch-export | GET | 批量导出成员（CSV/JSON）；v1.5 起支持 `updatedSince`（ISO-8601）增量游标 | S2S | 应用层 |

### 3.7 认证 / 统计 / 审计域（3 个，v1.5 新增）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 72 | API-AUTH-001 | /v1/auth/login | POST | 控制台操作员登录（iami_operator 凭证，服务端固定角色） | 公开端点（白名单+限流） | iam-admin 控制台 |
| 73 | API-STAT-001 | /v1/stats/console | GET | 控制台聚合统计（totals + 30 天增长 + 类型分布 + 成员 Top5） | WEB anyRole SUPER_ADMIN/PLATFORM_ADMIN | 运营后台 |
| 74 | API-AUDIT-001 | /v1/audit/logs | GET | 统一审计查询（账户/实名/成员/平台/控制台五源 UNION） | WEB anyRole SUPER_ADMIN/PLATFORM_ADMIN | 运营后台 |
| 79 | API-USER-020 | /v1/users/resolve?phone= | GET | 手机号解析用户（最小视图，userId 字符串化防 JS 精度截断；未注册 data=null） | WEB | 控制台/应用层 |

**总计：79 个接口**

### 3.8 事件外发域（2 个，v1.6 新增）

| # | 编号 | URL | Method | 用途 | 鉴权 | 调用方 |
|---|------|-----|--------|------|------|--------|
| 80 | API-EVT-001 | /v1/admin/outbox/dispatch | POST | 投递一批到期事件（≤batch-size；重试退避→DEAD） | WEB SUPER_ADMIN | 运维 crontab |
| 81 | API-EVT-002 | /v1/admin/retention/anonymize-cancelled | POST | 匿名化注销满 N 天用户（P2-3，默认关） | WEB SUPER_ADMIN | 运维 crontab |

**总计：81 个接口**

### 3.8.1 事件契约（Outbox）

- 事件体：`{type, aggregate:{type,id}, data, occurred_at}`（JSONB 存 iami_event_outbox.payload）
- 事件类型（v1.6）：user.created / user.updated / user.status_changed /
  account.created / account.status_changed /
  membership.invited / membership.accepted / membership.role_changed / membership.removed
- 投递：POST 订阅者 url，头 `X-Iam-Timestamp` / `X-Iam-Signature = HMAC-SHA256(secret, ts + "." + body)` / `X-Iam-Event-Type`
- 重试：失败退避 30s×2^n，超过 max-retry(5) 置 DEAD（查表人工处理）
- 配置：`iam4j.outbox.enabled`（默认 false）；订阅者经 iami_webhook_subscriber 表维护（events CSV 或 '*'）

---

## 四、单接口详述（核心接口）

> 以下详述每个域的代表性接口，完整接口清单见第三节。

### 4.1 API-USER-001: 创建用户

- **URL**：`POST /v1/users`
- **用途**：创建用户，自动创建个人号 + 所有者成员关系
- **鉴权**：S2S Token
- **幂等**：支持（`Idempotency-Key`，48h）

#### 请求 Body

| 字段 | 类型 | 必填 | 校验 | 说明 |
|------|------|------|------|------|
| nickname | string | 是 | 1-30 字符 | 昵称 |
| phone | string | 是 | `^1[3-9]\d{9}$` | 手机号（明文，服务端加密） |
| avatar_url | string | 否 | ≤ 255 字符 | 头像 URL |
| attributes | object | 否 | - | 动态属性 |

#### 请求示例

```json
{
  "nickname": "张三",
  "phone": "13812345678",
  "avatar_url": "https://cdn.example.com/avatar/default.png"
}
```

#### 响应 Body（成功）

| 字段 | 类型 | 说明 |
|------|------|------|
| code | integer | 0 |
| message | string | "success" |
| data.user_id | string | 用户 ID |
| data.nickname | string | 昵称 |
| data.avatar_url | string | 头像 |
| data.status | string | ACTIVE |
| data.default_account_id | string | 默认账户 ID（个人号） |
| data.created_at | integer | 创建时间戳（毫秒） |
| trace_id | string | 链路追踪 |
| timestamp | integer | 响应时间戳 |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user_id": "892310293123123",
    "nickname": "张三",
    "avatar_url": "https://cdn.example.com/avatar/default.png",
    "status": "ACTIVE",
    "default_account_id": "892310293123124",
    "created_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10101 | REQUIRED_MISSING | 缺少 nickname | "昵称不能为空" |
| 10102 | FORMAT_INVALID | phone 格式错误 | "手机号格式不正确" |
| 10401 | UNIQUE_CONFLICT | 手机号已绑定 | "该手机号已被注册" |
| 10501 | - | 重复提交（同 Idempotency-Key 不同 Body） | "请勿重复提交" |

---

### 4.2 API-USER-002: 查询用户

- **URL**：`GET /v1/users/{user_id}`
- **鉴权**：S2S Token

#### 路径参数

| 参数 | 类型 | 说明 |
|------|------|------|
| user_id | string | 用户 ID |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user_id": "892310293123123",
    "nickname": "张三",
    "avatar_url": "https://cdn.example.com/avatar/default.png",
    "status": "ACTIVE",
    "default_account_id": "892310293123124",
    "phone_masked": "138****5678",
    "email": "zhangsan@example.com",
    "created_at": 1718660400000,
    "updated_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10400 | NOT_FOUND | 用户不存在 | "用户不存在" |

---

### 4.3 API-ACCT-004: 升级为企业号

- **URL**：`POST /v1/accounts/{account_id}/upgrade-to-enterprise`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| enterprise_name | string | 是 | 企业名称（存入 account.name + enterprise_attr.name） |
| industry | string | 否 | 行业 |
| province | string | 否 | 省 |
| city | string | 否 | 市 |

#### 请求示例

```json
{
  "enterprise_name": "张三科技有限公司",
  "industry": "互联网",
  "province": "浙江",
  "city": "杭州"
}
```

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "account_id": "892310293123124",
    "type": "ENTERPRISE",
    "name": "张三科技有限公司",
    "real_name_status": "PENDING",
    "next_step": "complete_enterprise_real_name"
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10400 | NOT_FOUND | 账户不存在 | "账户不存在" |
| 10402 | STATE_CONFLICT | 非个人号 | "只有个人号可以升级" |
| 10402 | STATE_CONFLICT | 账户已冻结 | "账户已被冻结" |
| 10300 | - | 非所有者操作 | "无权升级：仅所有者可操作" |
| 10402 | STATE_CONFLICT | 未个人实名 | "请先完成个人实名" |

---

### 4.4 API-REAL-001: 个人实名

- **URL**：`POST /v1/users/{user_id}/real-name`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| real_name | string | 是 | 真实姓名 |
| id_type | string | 是 | ID_CARD / PASSPORT |
| id_no | string | 是 | 证件号（明文，服务端加密） |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user_id": "892310293123123",
    "real_name": "张三",
    "id_type": "ID_CARD",
    "verified_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10401 | UNIQUE_CONFLICT | 身份证已实名 | "该身份证号已被使用" |
| 10402 | STATE_CONFLICT | 已实名 | "用户已完成实名" |

---

### 4.5 API-REAL-007: 申请企业实名变更

- **URL**：`POST /v1/accounts/{account_id}/real-name/changes`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| change_type | string | 是 | LEGAL_PERSON / FULL_NAME / CREDIT_NO / BUSINESS_SCOPE |
| after_value | object | 是 | 变更后值（结构依 change_type 而定） |
| reason | string | 否 | 变更原因 |
| attachments | array | 否 | 证明材料 |

#### 请求示例

```json
{
  "change_type": "LEGAL_PERSON",
  "after_value": {
    "legal_person_user_id": "892310293123999"
  },
  "reason": "原法人张三离职",
  "attachments": [
    { "name": "工商变更证明.pdf", "url": "oss://..." }
  ]
}
```

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "change_id": "892310293124001",
    "account_id": "892310293123124",
    "change_type": "LEGAL_PERSON",
    "approval_status": "PENDING",
    "created_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10402 | STATE_CONFLICT | 未企业实名 | "账户未完成企业实名" |
| 10402 | STATE_CONFLICT | 新法人未个人实名 | "新法人未完成个人实名" |
| 10402 | STATE_CONFLICT | 已有待审批变更 | "已有待处理的变更申请" |

---

### 4.6 API-MEMB-005: 邀请成员

- **URL**：`POST /v1/accounts/{account_id}/invitations`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| user_id | string | 是 | 被邀请用户 ID |
| role_id | string | 是 | 角色 ID |
| remark | string | 否 | 邀请备注 |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "invitation_id": "892310293125001",
    "account_id": "892310293123124",
    "user_id": "892310293123999",
    "role_id": "892310293125000",
    "status": "PENDING",
    "created_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

---

### 4.7 API-MEMB-009: 成员列表（Offset 分页）

- **URL**：`GET /v1/accounts/{account_id}/members`
- **鉴权**：S2S Token

#### 查询参数

| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| page | integer | 否 | 页码，默认 1 |
| page_size | integer | 否 | 每页条数，默认 20，最大 100 |
| status | string | 否 | 状态筛选（ACTIVE/PENDING/SUSPENDED/REMOVED） |
| role_id | string | 否 | 角色筛选 |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "membership_id": "892310293126001",
        "user_id": "892310293123123",
        "nickname": "张三",
        "avatar_url": "https://...",
        "role_id": "892310293125000",
        "role_name": "owner",
        "status": "ACTIVE",
        "joined_at": 1718660400000
      }
    ],
    "total": 1,
    "page": 1,
    "page_size": 20,
    "has_more": false
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

---

### 4.8 API-USER-009: 绑定三方平台

- **URL**：`POST /v1/users/{user_id}/third-party-binds`
- **鉴权**：S2S Token（主要调用方：认证服务）
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| platform_type | string | 是 | douyin/wechat/... |
| third_party_uid | string | 是 | 平台 openid |
| third_party_unionid | string | 否 | 平台 unionid |
| nickname | string | 否 | 平台昵称 |
| avatar_url | string | 否 | 平台头像 |
| extra | object | 否 | 平台特有属性 |

#### 请求示例

```json
{
  "platform_type": "douyin",
  "third_party_uid": "openid_xxx",
  "nickname": "张三的抖音",
  "avatar_url": "https://p3-sign.douyinpic.com/...",
  "extra": {
    "douyin_id": "zhangsan888",
    "follower_count": 1234
  }
}
```

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "bind_id": "892310293127001",
    "user_id": "892310293123123",
    "platform": {
      "type": "douyin",
      "name": "抖音",
      "icon_url": "https://..."
    },
    "third_party_uid": "openid_xxx",
    "nickname": "张三的抖音",
    "avatar_url": "https://...",
    "bound_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10401 | UNIQUE_CONFLICT | 重复绑定 | "用户已绑定该抖音号" |
| 10402 | STATE_CONFLICT | 平台已下架 | "该平台已下架" |
| 10402 | STATE_CONFLICT | 超过绑定上限 | "超过最大绑定数" |

---

### 4.9 API-PLAT-004: 新增三方平台（Admin）

- **URL**：`POST /v1/admin/third-party-platforms`
- **鉴权**：Admin S2S Token + 二次校验（X-Second-Factor）

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| platform_type | string | 是 | xiaohongshu/kuaishou/... |
| platform_name | string | 是 | 小红书/快手/... |
| icon_url | string | 否 | 平台图标 |
| bind_count_limit | integer | 否 | 单用户最大绑定数，默认 1 |
| sort_order | integer | 否 | 展示顺序 |
| platform_ext | object | 否 | 透传 JSON（认证服务可用可不用） |
| remark | string | 否 | 备注 |

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": "1001",
    "platform_type": "xiaohongshu",
    "platform_name": "小红书",
    "icon_url": "https://...",
    "bind_count_limit": 1,
    "sort_order": 5,
    "is_active": true,
    "has_platform_ext": true,
    "platform_ext_size": 256,
    "created_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

> **注意**：`platform_ext` 明文不返回，仅返回 `has_platform_ext` 和 `platform_ext_size`。

---

### 4.10 API-USER-018: 用户合并

- **URL**：`POST /v1/users/merge`
- **用途**：将 source 用户的数据（手机/邮箱/三方绑定/成员关系）合并到 target 用户，source 软删除
- **鉴权**：Admin S2S Token + 二次校验
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| source_user_id | string | 是 | 被合并用户（吸收后软删除） |
| target_user_id | string | 是 | 合并目标用户（保留） |
| conflict_strategy | string | 否 | SKIP（跳过冲突，默认）/ OVERWRITE（覆盖） |
| reason | string | 否 | 合并原因（客服记录） |

#### 请求示例

```json
{
  "source_user_id": "892310293123999",
  "target_user_id": "892310293123123",
  "conflict_strategy": "SKIP",
  "reason": "用户用不同手机号注册了两个账号，客服合并"
}
```

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "target_user_id": "892310293123123",
    "source_user_id": "892310293123999",
    "merged_items": {
      "phones": 1,
      "emails": 1,
      "third_party_binds": 2,
      "memberships": 3
    },
    "skipped_conflicts": [
      { "type": "THIRD_PARTY_BIND", "platform_type": "douyin", "reason": "目标用户已绑定该平台" }
    ],
    "source_status": "CANCELLED",
    "merged_at": 1718660400000
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 合并规则

| 数据类型 | 合并行为 |
|---------|---------|
| 手机 | source 的手机迁到 target，冲突（同手机号）时按 conflict_strategy 处理 |
| 邮箱 | 同上 |
| 三方绑定 | source 的绑定迁到 target，冲突（同平台同 openid）时跳过 |
| 成员关系 | source 的 ACTIVE 关系迁到 target，冲突（同账户同角色）时跳过 |
| 实名 | 保留 target 的实名，不动 source 的实名（source 软删除） |
| 标签 | source 的标签迁到 target，冲突（同标签名）时跳过 |
| 个人号 | source 的个人号软删除，不迁移（target 已有自己的个人号） |
| 审计日志 | 保留不动（合规要求） |

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10400 | NOT_FOUND | source 或 target 不存在 | "用户不存在" |
| 10402 | STATE_CONFLICT | source 已注销 | "被合并用户已注销" |
| 10402 | STATE_CONFLICT | source == target | "不能合并同一用户" |
| 10402 | STATE_CONFLICT | source 有待处理实名变更 | "被合并用户有待处理的实名变更" |

---

### 4.11 API-USER-019: 实名状态查询

- **URL**：`GET /v1/users/{user_id}/real-name/status`
- **用途**：轻量查询"该用户是否已实名"，不返回敏感信息
- **鉴权**：S2S Token

#### 响应示例

```json
{
  "code": 0,
  "message": "success",
  "data": {
    "user_id": "892310293123123",
    "is_verified": true,
    "verified_at": 1718660400000,
    "id_type": "ID_CARD"
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

> **与 API-REAL-002 的区别**：本接口不返回 `real_name` / `id_no` 等敏感信息，仅返回布尔状态 + 时间 + 证件类型。95% 的业务场景只需此接口。

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10400 | NOT_FOUND | 用户不存在 | "用户不存在" |

---

### 4.12 API-MEMB-018: 批量导入成员

- **URL**：`POST /v1/accounts/{account_id}/members/batch-import`
- **用途**：按手机号批量匹配用户并创建成员关系，返回部分成功（10700）
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| members | array | 是 | 成员列表，maxItems=100 |
| members[].phone | string | 是 | 手机号（用于匹配用户） |
| members[].role_id | string | 是 | 角色 ID |
| members[].remark | string | 否 | 备注 |

#### 请求示例

```json
{
  "members": [
    { "phone": "13812345001", "role_id": "892310293125000", "remark": "销售一组" },
    { "phone": "13812345002", "role_id": "892310293125000" },
    { "phone": "13812345003", "role_id": "892310293125001", "remark": "财务" }
  ]
}
```

#### 响应示例（部分成功 10700）

```json
{
  "code": 10700,
  "message": "部分操作成功",
  "data": {
    "success_count": 2,
    "failure_count": 1,
    "successes": [
      { "phone": "13812345001", "user_id": "892310293123001", "membership_id": "892310293128001", "status": "PENDING" },
      { "phone": "13812345002", "user_id": "892310293123002", "membership_id": "892310293128002", "status": "PENDING" }
    ],
    "failures": [
      { "phone": "13812345003", "error_code": "USER_NOT_FOUND", "message": "该手机号未注册" }
    ]
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

#### 错误码

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 10102 | FORMAT_INVALID | members 超过 100 条 | "单次最多导入 100 个成员" |
| 10402 | STATE_CONFLICT | 超过成员配额 | "超过账户最大成员数" |

---

### 4.13 API-MEMB-019: 批量移除成员

- **URL**：`POST /v1/accounts/{account_id}/members/batch-remove`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| user_ids | array | 是 | 用户 ID 列表，maxItems=100 |
| reason | string | 否 | 移除原因 |

#### 请求示例

```json
{
  "user_ids": ["892310293123001", "892310293123002", "892310293123003"],
  "reason": "批量离职处理"
}
```

#### 响应示例（部分成功 10700）

```json
{
  "code": 10700,
  "message": "部分操作成功",
  "data": {
    "success_count": 2,
    "failure_count": 1,
    "successes": [
      { "user_id": "892310293123001", "status": "REMOVED" },
      { "user_id": "892310293123002", "status": "REMOVED" }
    ],
    "failures": [
      { "user_id": "892310293123003", "error_code": "IS_OWNER", "message": "所有者不可移除" }
    ]
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

---

### 4.14 API-MEMB-020: 批量修改成员角色

- **URL**：`PATCH /v1/accounts/{account_id}/members/batch-role`
- **鉴权**：S2S Token
- **幂等**：支持

#### 请求 Body

| 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|
| user_ids | array | 是 | 用户 ID 列表，maxItems=100 |
| role_id | string | 是 | 目标角色 ID |

#### 请求示例

```json
{
  "user_ids": ["892310293123001", "892310293123002", "892310293123003"],
  "role_id": "892310293125002"
}
```

#### 响应示例（部分成功 10700）

```json
{
  "code": 10700,
  "message": "部分操作成功",
  "data": {
    "success_count": 3,
    "failure_count": 0,
    "successes": [
      { "user_id": "892310293123001", "old_role_id": "892310293125000", "new_role_id": "892310293125002" },
      { "user_id": "892310293123002", "old_role_id": "892310293125000", "new_role_id": "892310293125002" },
      { "user_id": "892310293123003", "old_role_id": "892310293125001", "new_role_id": "892310293125002" }
    ],
    "failures": []
  },
  "error": null,
  "trace_id": "c0a8010116983728001",
  "timestamp": 1718660400000
}
```

---

### 4.15 API-AUTH-001: 控制台操作员登录（v1.5 凭证体系）

- **URL**：`POST /v1/auth/login`
- **鉴权**：公开端点（access-token / rate-limit 白名单）
- **限流**：启用（framework4j rate-limit）

#### 请求 Body

```json
{
  "operator_key": "e2e-operator-key"
}
```

> **⚠️ v1.5 Breaking**：旧版请求体中的 `roles` 字段（客户端自报角色）**已被忽略**。
> 角色集由 `iami_operator` 凭证记录在服务端固定；多操作员经 `iam4j.auth.operators`
> 配置播种，旧单 `IAM4J_OPERATOR_KEY` 自动播种为 console-admin（全量角色）。

#### 响应 Body（成功 data 字段，SNAKE_CASE）

| 字段 | 类型 | 说明 |
|------|------|------|
| access_token | string | WEB 策略 JWT |
| expires_in | long | 秒 |
| token_type | string | Bearer |
| roles | string[] | 服务端固定角色集（SUPER_ADMIN/PLATFORM_ADMIN/ACCOUNT_ADMIN 子集） |
| operator_name | string | 操作员显示名（凭证记录） |

#### 错误码

| code | 场景 | message |
|------|------|---------|
| 10204 | key 无效 / 未知 | 操作员密钥无效 |
| 10402 | 凭证已停用 | 当前状态不允许此操作: operator |

#### 审计归因（v1.5 关键变化）

签发的 token `uid` claim = 真实 `iami_operator.id`（原恒为 "0"），
成员审计 / 平台审计 / 框架级 `@Auditable`（audit_log，hash 链）的操作人字段自动归因到具体操作员。

### 4.16 API-AUDIT-001 / API-STAT-001 查询参数（v1.5 简表）

**GET /v1/audit/logs**（@ModelAttribute camelCase 绑定，全部可空）：

| 参数 | 说明 |
|------|------|
| source | ACCOUNT / REALNAME / MEMBERSHIP / PLATFORM / CONSOLE |
| action | 动作关键字 ILIKE（如 FREEZE、ROLE） |
| actor | 操作人 ID（Long） |
| from / to | ISO-8601 时间段（含边界） |
| page / size | 缺省 1 / 20，size ≤ 200 |

响应 `records[]` 归一化字段：`source / action / target_id / actor_id / summary / trace_id / created_at`。

**GET /v1/stats/console**：无参数；返回
`totals{users,accounts,memberships,pending_real_name_changes,pending_invitations}`、
`users_created_daily[{date,count}]`（近 30 天）、
`account_type_distribution[{type,count}]`、
`top_accounts_by_members[{account_id,name,member_count}]`。

---

## 五、错误码体系

### 5.1 通用错误码（对齐 mc-api-spec v1.7）

| code | 子类型 | 场景 | message |
|------|--------|------|---------|
| 0 | - | 成功 | "success" |
| 10100 | - | 通用参数错误 | "请求参数错误" |
| 10101 | REQUIRED_MISSING | 必填缺失 | "{field} 不能为空" |
| 10102 | FORMAT_INVALID | 格式不正确 | "{field} 格式不正确" |
| 10200 | - | 未登录 | "未登录" |
| 10201 | - | Token 失效 | "Token 已失效" |
| 10202 | - | Token 过期 | "Token 已过期" |
| 10300 | - | 权限不足 | "无权操作" |
| 10301 | - | 无数据权限 | "无权操作该资源" |
| 10400 | NOT_FOUND | 资源不存在 | "{resource} 不存在" |
| 10401 | UNIQUE_CONFLICT | 唯一性冲突 | "{field} 已存在" |
| 10402 | STATE_CONFLICT | 状态冲突 | "当前状态不允许此操作" |
| 10500 | - | 限流 | "请求过于频繁" |
| 10501 | - | 重复提交 | "请勿重复提交" |
| 10700 | - | 部分成功 | "部分操作成功" |
| 10900 | - | 内部错误 | "系统内部错误" |
| 10901 | - | 三方超时 | "三方服务超时" |

### 5.2 业务自定义错误码（106xx）

| code | 场景 | message |
|------|------|---------|
| 10601 | 身份证号已实名 | "该身份证号已被使用" |
| 10602 | 信用代码已实名 | "该统一社会信用代码已被使用" |
| 10603 | 实名不可撤销 | "实名完成后不可撤销" |
| 10604 | 升级不可逆 | "企业号不可降级为个人号" |
| 10605 | 新法人未实名 | "新法人未完成个人实名" |
| 10606 | 已有待审批变更 | "已有待处理的实名变更申请" |
| 10607 | 超过绑定上限 | "超过该平台最大绑定数" |
| 10608 | 系统角色不可删 | "系统内置角色不可删除" |
| 10609 | 所有者不可移除 | "账户所有者不可直接移除，请先变更所有者" |
| 10610 | 法人不可移除 | "法人不可直接移除，请先变更法人" |
| 10611 | 用户未注册 | "该手机号未注册" |
| 10612 | 超过成员配额 | "超过账户最大成员数" |
| 10613 | 合并冲突 | "存在数据冲突，请检查 conflict_strategy" |
| 10614 | 合并前置条件不满足 | "被合并用户有待处理的实名变更/邀请" |

### 5.3 S2S 鉴权错误码（102xx 扩展）

| code | 场景 | message |
|------|------|---------|
| 10210 | S2S Token 无效 | "服务间凭证无效" |
| 10211 | 服务不在信任列表 | "调用方服务不在信任列表" |
| 10212 | Admin 权限不足 | "需要管理员权限" |
| 10213 | 二次校验失败 | "二次校验失败" |

---

## 六、分页规范

### 6.1 分页模式选型

| 场景 | 模式 | 请求参数 | 响应字段 |
|------|------|---------|---------|
| 成员列表/变更记录 | Offset | `page` + `page_size` | list/total/page/page_size/has_more |
| 审计日志（海量） | Cursor | `cursor` + `limit` | list/next_cursor/has_more |

### 6.2 Offset 分页响应

```json
{
  "data": {
    "list": [ ... ],
    "total": 100,
    "page": 1,
    "page_size": 20,
    "has_more": true
  }
}
```

### 6.3 Cursor 分页响应

```json
{
  "data": {
    "list": [ ... ],
    "next_cursor": "eyJpZCI6MTIzfQ==",
    "has_more": true
  }
}
```

> Cursor 分页无 `total`（避免大表 count）。

---

## 七、版本与兼容性

### 7.1 版本策略

- URL 版本：`/v1/` → `/v2/`（不兼容变更升版本）
- 兼容变更：加可选字段、加响应字段（直接加）
- 不兼容变更：删字段、改类型、改语义（先 deprecated → 下版本删）

### 7.2 废弃流程

1. 标 `deprecated: true` + 文档公告
2. 邮件/群通知
3. 观察流量
4. 下版本删除

---

## 八、P0 合规检查

| # | 检查项 | 状态 |
|---|--------|------|
| 1 | 首页有基础信息表 + 修订历史 | ✅ |
| 2 | 资源建模章节存在 | ✅ |
| 3 | 接口清单完整（编号/URL/Method/鉴权/调用方） | ✅ |
| 4 | 每接口有 8 要素 | ✅（核心接口详述，其余见清单） |
| 5 | 字段命名 snake_case | ✅ |
| 6 | 业务异常 HTTP 200 + 6 字段信封 | ✅ |
| 7 | 写操作支持 Idempotency-Key | ✅ |
| 8 | ID 必须 String | ✅ |

---

## 九、接口与数据库对齐说明

> 接口字段与数据库字段的映射关系和差异说明，确保两层设计一致。

### 9.1 有意差异（接口层转换，无需修改）

| 差异类型 | 说明 |
|---------|------|
| **ID 类型** | 接口 `string` ↔ DB `BIGINT/BIGSERIAL`。雪花 ID 一律 String 输出（mc-api-spec 铁律） |
| **时间格式** | 接口 `integer`（毫秒时间戳） ↔ DB `TIMESTAMPTZ`。序列化时转换 |
| **加密字段** | 接口明文 `phone`/`id_no` ↔ DB `phone_hash`+`phone_encrypted`。应用层加密后存 DB |
| **脱敏字段** | 接口 `phone_masked` ↔ DB 无（从 `phone_encrypted` 解密后脱敏计算） |
| **计算字段** | `has_platform_ext`/`platform_ext_size` ↔ DB 无（从 `platform_ext` JSONB 是否非空 + 字节数计算） |
| **流程字段** | `next_step`/`real_name_status` ↔ DB 无（业务流程引导字段，运行时推断） |
| **is_deleted** | DB 有，接口不暴露。内部字段，不对外 |
| **hash/encrypted** | DB 有，接口不暴露。安全字段，禁止外泄 |
| **invitation_id** | 接口用 `invitation_id` ↔ DB 用 `iami_membership.id`（PENDING 状态即邀请，无独立邀请表） |

### 9.2 命名映射（接口 ↔ DB）

| 接口字段 | DB 字段 | 说明 |
|---------|---------|------|
| `user_id` | `iami_user.id` | 主键，接口用业务名 |
| `account_id` | `iami_account.id` | 主键 |
| `bind_id` | `iami_user_third_party_bind.id` | 主键 |
| `membership_id` | `iami_membership.id` | 主键 |
| `change_id` | `iami_account_real_name_change_log.id` | 主键 |
| `role_id` | `iami_account_role.id` | 主键 |
| `enterprise_name` | `account.name` + `enterprise_attr.name` | 请求字段，写入两张表 |
| `platform_type` | `iami_platform.platform_type` | 业务标识（接口用 type，DB 存 id 关联） |
| `role_name` | `iami_account_role.name` | 接口加前缀便于理解 |
| `icon_url` | `iami_platform.icon_url` | 已对齐 ✅ |

### 9.3 已修复的对齐问题

| # | 问题 | 修复 |
|---|------|------|
| 1 | DB `iami_membership` 缺 `remark` 字段（接口 API-MEMB-005 请求有 `remark`） | ✅ DB 设计 + SQL 已加 `remark VARCHAR(255) DEFAULT ''` |
| 2 | 接口 `platform.icon` 与 DB `icon_url` 不一致 | ✅ 接口已改为 `icon_url` |
| 3 | 接口 `enterprise_name` 与 DB `name` 不一致 | ✅ 接口注释已说明"存入 account.name + enterprise_attr.name" |

### 9.4 待后续详述接口对齐项

以下接口目前仅在清单中列出（未详述字段），后续补充时需确保与 DB 对齐：

| 接口 | 需对齐的 DB 表 | 注意事项 |
|------|--------------|---------|
| API-USER-004 绑定手机 | `iami_user_phone` | 请求传明文 phone，DB 存 hash+encrypted |
| API-USER-006 绑定邮箱 | `iami_user_email` | 含 `is_primary` 字段 |
| API-ACCT-007 地址列表 | `iami_account_address` | 含 province/city/district/street/detail/postal_code/coordinate/recipient/contact_phone/is_default |
| API-ACCT-001 创建账户 | `iami_account` + `iami_enterprise_attr` | 企业账户需同时写入 enterprise_attr |
| API-REAL-004 企业实名 | `iami_account_real_name` | 含 legal_person_user_id/credit_no/full_name/business_scope |
| API-MEMB-001 创建角色 | `iami_account_role` | 含 display_name/is_system/sort_order |
| API-MEMB-013 移除成员 | `iami_membership` | 软删除：status→REMOVED, left_at 设置 |

---

**文档结束。共 71 个接口，覆盖用户/账户/成员/实名/三方平台全量场景 + P0 业务增强（用户合并/实名状态查询/批量成员操作），遵循 mc-api-spec v1.7 + mc-doc-api v1.0 规范。**

---

## 十、71 API 全量契约（v1.1.0 补全）

> §4.1~4.14 已给出 14 个核心 API 的详细契约（含 DTO 字段定义、SQL 关联）。本节对剩余 57 个 API
> 用统一 9 字段表格（路径/方法/请求字段/响应字段/错误码/鉴权/限流/幂等/审计）补全，作为 frontend / QA / 业务方的对外契约。

> **共 71 API**：USER 19 + PLATFORM 7 + ACCOUNT 12 + REALNAME 12 + MEMBERSHIP 21 = 71

### 10.1 公共约定（所有 API 都遵循）

| 维度 | 取值 |
|---|---|
| 鉴权（默认） | `@RequiresToken("WEB")` |
| 鉴权（admin 域） | `@RequiresToken("ADMIN")` 或 X-User-Roles 含 admin |
| 幂等（写操作） | 请求头 `Idempotency-Key: <uuid>`（framework4j 自动判重，48h 保留） |
| 限流（默认） | 公开类 100/m by IP；写操作 100/m by user；批量 import/remove/role 5/m by user |
| 审计（写） | framework4j `@Auditable` 自动记录（actor、ip、action、before/after JSONB） |
| 鉴权未激活 | 所有 71 endpoint 已挂 `@RequiresToken`；service 模式启 `framework4j.access-token.path-patterns: [/v1/**]` 后立即生效 |

### 10.2 USER 域（19 API — USER-001~019）

| API ID | 路径 | Method | 请求关键字段 | 响应关键字段 | 错误码 | 鉴权 | 限流 | 幂等 | 审计 |
|---|---|---|---|---|---|---|---|---|---|
| USER-001 | /v1/users | POST | nickname, phone | user_id, nickname, phone_masked | 10401, 10106 | WEB | 60/m | Y | Y |
| USER-002 | /v1/users/{id} | GET | - | user_id, nickname, phone_masked, email | 10400 | WEB | 1000/m | N | N |
| USER-003 | /v1/users/{id} | PATCH | nickname?, avatar_url?, attributes? | 更新后 user | 10400 | WEB | 60/m | Y | Y |
| USER-004 | /v1/users/{id}/phones | POST | phone | phone_id, phone_masked, is_primary | 10401, 10611 | WEB | 10/m | Y | Y |
| USER-005 | /v1/users/{id}/phones/{phoneId} | DELETE | - | - | 10400 | WEB | 10/m | Y | Y |
| USER-006 | /v1/users/{id}/emails | POST | email | email_id, email_masked, is_primary | 10401 | WEB | 10/m | Y | Y |
| USER-007 | /v1/users/{id}/emails/{emailId} | DELETE | - | - | 10400 | WEB | 10/m | Y | Y |
| USER-008 | /v1/users/{id}/third-party-binds | GET | - | binds[] | - | WEB | 1000/m | N | N |
| USER-009 | /v1/users/{id}/third-party-binds | POST | platform, open_id | bind_id, platform | 10401, 10607 | WEB | 20/m | Y | Y |
| USER-010 | /v1/users/{id}/third-party-binds/{bindId} | DELETE | - | - | 10400 | WEB | 20/m | Y | Y |
| USER-011 | /v1/users/{id}/tags | GET | - | tags[] | - | WEB | 1000/m | N | N |
| USER-012 | /v1/users/{id}/tags | PUT | tags[{category,value,label}] | updated tags[] | 10106 | WEB | 60/m | Y | Y |
| USER-013 | /v1/users/{id}/tags/{tagName} | DELETE | - | - | 10400 | WEB | 60/m | Y | Y |
| USER-014 | /v1/users/{id}/accounts | GET | - | accounts[] | - | WEB | 1000/m | N | N |
| USER-015 | /v1/users/{id}/default-account | GET | - | account_id, type | 10400 | WEB | 1000/m | N | N |
| USER-016 | /v1/users/{id}/default-account | PUT | account_id | default switched | 10400, 10300 | WEB | 30/m | Y | Y |
| USER-017 | /v1/users/{id}/status | PATCH | status, reason | updated user | 10400, 10402 | WEB | 30/m | Y | Y |
| USER-018 | /v1/users/merge | POST | source_user_id, target_user_id, conflict_strategy | merged user_id | 10400, 10613, 10614 | WEB | 5/m | Y | Y |
| USER-019 | /v1/users/{id}/real-name/status | GET | - | is_real_named, full_name_masked, id_type | - | WEB | 1000/m | N | N |

### 10.3 PLATFORM 域（7 API — PLAT-001~007）

| API ID | 路径 | Method | 请求关键字段 | 响应关键字段 | 错误码 | 鉴权 | 限流 | 幂等 | 审计 |
|---|---|---|---|---|---|---|---|---|---|
| PLAT-001 | /v1/third-party-platforms | GET | - | active platforms[] | - | WEB | 1000/m | N | N |
| PLAT-002 | /v1/third-party-platforms/{type} | GET | - | platform dto | 10400 | WEB | 1000/m | N | N |
| PLAT-003 | /v1/admin/third-party-platforms | GET | keyword?, status?, page, size | page of admin dtos | - | ADMIN | 200/m | N | N |
| PLAT-004 | /v1/admin/third-party-platforms | POST | platform_type, platform_name, ... | created admin dto | 10401 | ADMIN | 20/m | Y | Y |
| PLAT-005 | /v1/admin/third-party-platforms/{id} | PATCH | partial fields | updated admin dto | 10400 | ADMIN | 20/m | Y | Y |
| PLAT-006 | /v1/admin/third-party-platforms/{id}/status | PATCH | action(ACTIVATE/DEACTIVATE) | updated admin dto | 10400, 10402 | ADMIN | 30/m | Y | Y |
| PLAT-007 | /v1/admin/third-party-platforms/audit-logs | GET | platform_id?, action?, page, size | page of audit log dtos | - | ADMIN | 1000/m | N | N |

### 10.4 ACCOUNT 域（12 API — ACCT-001~012）

| API ID | 路径 | Method | 请求关键字段 | 响应关键字段 | 错误码 | 鉴权 | 限流 | 幂等 | 审计 |
|---|---|---|---|---|---|---|---|---|---|
| ACCT-001 | /v1/accounts | POST | name, type(ENTERPRISE), attributes | admin dto, status | 10401 | ADMIN | 30/m | Y | Y |
| ACCT-002 | /v1/accounts/{id} | GET | - | admin dto + enterprise_attr | 10400 | WEB | 1000/m | N | N |
| ACCT-003 | /v1/accounts/{id} | PATCH | name?, attributes? | updated admin dto | 10400 | WEB | 30/m | Y | Y |
| ACCT-004 | /v1/accounts/{id}/upgrade-to-enterprise | POST | enterprise_name, industry?, province?, city? | upgraded admin dto | 10604, 10605 | WEB | 5/m | Y | Y |
| ACCT-005 | /v1/accounts/{id}/status | PATCH | status, reason | updated dto | 10400, 10402 | ADMIN | 30/m | Y | Y |
| ACCT-006 | /v1/accounts/{id}/change-logs | GET | page, size | page of change logs | - | WEB | 1000/m | N | N |
| ACCT-007 | /v1/accounts/{id}/addresses | GET | - | addresses[] | - | WEB | 1000/m | N | N |
| ACCT-008 | /v1/accounts/{id}/addresses | POST | province/city/district/street/detail/postal_code/recipient/contact_phone/is_default | created address | 10401 | WEB | 30/m | Y | Y |
| ACCT-009 | /v1/accounts/{id}/addresses/{addrId} | PATCH | partial fields | updated address | 10400 | WEB | 30/m | Y | Y |
| ACCT-010 | /v1/accounts/{id}/addresses/{addrId} | DELETE | - | - | 10400 | WEB | 30/m | Y | Y |
| ACCT-011 | /v1/accounts/{id}/tags | GET | - | tags[] | - | WEB | 1000/m | N | N |
| ACCT-012 | /v1/accounts/{id}/tags | PUT | tags[] or tag_ids[] | final tag_ids[] | 10106 | WEB | 30/m | Y | Y |

### 10.5 REALNAME 域（12 API — REAL-001~012）

| API ID | 路径 | Method | 请求关键字段 | 响应关键字段 | 错误码 | 鉴权 | 限流 | 幂等 | 审计 |
|---|---|---|---|---|---|---|---|---|---|
| REAL-001 | /v1/users/{id}/real-name | POST | real_name, id_type, id_no | is_real_named=true | 10402, 10601 | WEB | 5/m | Y | Y |
| REAL-002 | /v1/users/{id}/real-name | GET | - | real_name_masked, id_type_masked | 10400 | WEB | 1000/m | N | N |
| REAL-003 | /v1/users/{id}/real-name/logs | GET | page, size | page of real-name logs | - | WEB | 1000/m | N | N |
| REAL-004 | /v1/accounts/{id}/real-name | POST | legal_person_user_id, credit_no, full_name, business_scope | account real-name dto | 10400, 10602, 10605 | WEB | 5/m | Y | Y |
| REAL-005 | /v1/accounts/{id}/real-name | GET | version? | real-name dto (current or by version) | 10400 | WEB | 1000/m | N | N |
| REAL-006 | /v1/accounts/{id}/real-name/logs | GET | version?, page, size | page of account real-name logs | - | WEB | 1000/m | N | N |
| REAL-007 | /v1/accounts/{id}/real-name/changes | POST | change_type(FULL_NAME/BUSINESS_SCOPE/CREDIT_NO), payload, attachments | change_dto, status=PENDING | 10606 | WEB | 5/m | Y | Y |
| REAL-008 | /v1/accounts/{id}/real-name/changes | GET | status?, page, size | page of changes | - | WEB | 1000/m | N | N |
| REAL-009 | /v1/real-name/changes/{id}/confirm | POST | confirm_payload | change_dto (confirmed) | 10402 | WEB | 10/m | Y | Y |
| REAL-010 | /v1/real-name/changes/{id}/approve | POST | reason? | new version applied | 10400, 10402, 10300 | ADMIN | 20/m | Y | Y |
| REAL-011 | /v1/real-name/changes/{id}/reject | POST | reason | rejected change dto | 10402 | ADMIN | 20/m | Y | Y |
| REAL-012 | /v1/real-name/changes/{id} | GET | - | detailed change dto | 10400 | WEB | 1000/m | N | N |

### 10.6 MEMBERSHIP 域（21 API — MEMB-001~021）

| API ID | 路径 | Method | 请求关键字段 | 响应关键字段 | 错误码 | 鉴权 | 限流 | 幂等 | 审计 |
|---|---|---|---|---|---|---|---|---|---|
| MEMB-001 | /v1/accounts/{id}/roles | GET | - | roles[] | - | WEB | 1000/m | N | N |
| MEMB-002 | /v1/accounts/{id}/roles | POST | name, display_name?, sort_order? | created role | 10401 | WEB | 30/m | Y | Y |
| MEMB-003 | /v1/accounts/{id}/roles/{roleId} | PATCH | display_name?, sort_order? | updated role | 10400, 10402 | WEB | 30/m | Y | Y |
| MEMB-004 | /v1/accounts/{id}/roles/{roleId} | DELETE | - | - | 10400, 10402 | WEB | 30/m | Y | Y |
| MEMB-005 | /v1/accounts/{id}/invitations | POST | user_id, role_id, remark? | invitation_dto (PENDING) | 10400, 10401 | WEB | 100/m | Y | Y |
| MEMB-006 | /v1/accounts/{id}/invitations | GET | - | pending invitations[] | - | WEB | 1000/m | N | N |
| MEMB-007 | /v1/invitations/{id}/accept | POST | - | membership dto (ACTIVE) | 10402 | WEB | 30/m | Y | Y |
| MEMB-008 | /v1/invitations/{id}/reject | POST | reason? | membership dto (REJECTED) | 10402 | WEB | 30/m | Y | Y |
| MEMB-009 | /v1/accounts/{id}/members | GET | status?, role_id?, page, size | page of members | - | WEB | 1000/m | N | N |
| MEMB-010 | /v1/accounts/{id}/members/{userId} | GET | - | member dto + tags[] | 10400 | WEB | 1000/m | N | N |
| MEMB-011 | /v1/accounts/{id}/members/{userId}/role | PATCH | role_id | updated member | 10400 | WEB | 30/m | Y | Y |
| MEMB-012 | /v1/accounts/{id}/members/{userId}/status | PATCH | status(SUSPEND/RESUME), reason | updated member | 10400, 10402 | WEB | 30/m | Y | Y |
| MEMB-013 | /v1/accounts/{id}/members/{userId} | DELETE | reason? | - | 10400, 10609, 10610 | WEB | 30/m | Y | Y |
| MEMB-014 | /v1/accounts/{id}/members/{userId}/leave | POST | - | member dto (REMOVED) | 10400 | WEB | 30/m | Y | Y |
| MEMB-015 | /v1/accounts/{id}/members/{userId}/audit | GET | page, size | page of membership audit logs | - | WEB | 1000/m | N | N |
| MEMB-016 | /v1/memberships/{id}/tags | GET | - | membership tags[] | - | WEB | 1000/m | N | N |
| MEMB-017 | /v1/memberships/{id}/tags | PUT | tag_ids[] or tags[] | final tag_ids[] | 10106 | WEB | 30/m | Y | Y |
| MEMB-018 | /v1/accounts/{id}/members/batch-import | POST | members[{phone, role_id/role_name, remark}] | successes[], failures[] (10700 partial) | 10611, 10401 | WEB | 5/m | Y | Y |
| MEMB-019 | /v1/accounts/{id}/members/batch-remove | POST | user_ids[] | successes[], failures[] | 10400 | WEB | 5/m | Y | Y |
| MEMB-020 | /v1/accounts/{id}/members/batch-role | PATCH | user_ids[], role_id | successes[], failures[] | 10400 | WEB | 5/m | Y | Y |
| MEMB-021 | /v1/accounts/{id}/members/batch-export | GET | status?, role_id? | members[] | - | WEB | 30/m | N | N |

### 10.7 错误码速查

详见 §5。本节契约涉及的非常用业务码：

| 错误码 | 触发场景 | 出现于 |
|---|---|---|
| 10601 | 身份证号已实名（uk_id_no_hash 冲突） | REAL-001 |
| 10602 | 信用代码已实名（uk_credit_no_hash 冲突） | REAL-004 |
| 10603 | 实名不可撤销（业务规则） | REAL-* |
| 10604 | 已是企业号（升级不可逆） | ACCT-004 |
| 10605 | 操作人未完成个人实名 | ACCT-004, REAL-004 |
| 10606 | 已有待审批变更（双重申请拦截） | REAL-007 |
| 10607 | 超过绑定上限 | USER-009 |
| 10608 | 系统角色不可删 | MEMB-004 |
| 10609 | 所有者不可移除（需先变更所有者） | MEMB-013 |
| 10610 | 法人不可移除（需先变更法人） | MEMB-013 |
| 10611 | 用户未注册（按 phone 导入失败） | MEMB-018 |
| 10612 | 超过账户成员配额 | MEMB-005 (预留) |
| 10613 | 合并冲突 | USER-018 |
| 10614 | 合并前置条件不满足 | USER-018 |
| 10700 | 部分成功（批量 import/remove/role-change） | MEMB-018/019/020 |
