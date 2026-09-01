# Changelog

格式参考 Keep a Changelog；版本号独立于 framework4j（后端框架基线见各条目）。

## [v1.7.0] - 2026-09-01

benefit4j 对比借鉴全部落地（见 documents/与benefit4j技术对比.md）。

### 新增

- 出站签名对齐 mc-java-security §6：SignatureUtil.buildStringToSign/sign（BASE64），
  头改 X-Access-Key/X-Timestamp/X-Nonce/X-Signature；删除内联 HMAC
- Outbox CAS 认领（claimForDispatch 条件更新）防多实例重复投递；
  可选内置调度 IamOutboxInternalScheduler（internal-scheduler=true）
- 平台凭证运行时闭环：V11 secret_encrypted（AES-GCM 可逆）+
  PlatformCredentialSecretProvider 覆盖框架 SecretProvider +
  独立签名网关面 /v1/platform/**（@RequiresSignature）+
  S2sSignatureInterceptor 出站签名（mode=remote 配置密钥后自动注入四头）
- refresh token 轮换：框架 RefreshTokenService.generateTokenPair + POST /v1/auth/refresh；
  前端 401 单飞刷新 + 原请求重放（移植 benefit4j 模式）
- framework4j v1.4.2 → v1.5.1（framework4j-tenant 进入 classpath，启用待多租户路线图）

### 变更

- token 策略 key 增 jti（多端/多操作员会话并存；修复集成测试单会话互顶 403）
- 测试侧 generateToken 全部补 jti

### 不采纳（评估记录）

- 独立 it 集成测试模块：iam4j 集成测试测的是 app 装配体，拆分需复制装配配置引入漂移（与 benefit4j starter 自含结构不同）

## [v1.6.0] - 2026-08-29

竞品报告全部条目收口（B 文档自动化 / C 性能基线 / F 留存策略 / A Outbox）。

### 新增

- 事件外发（P1-1）：V9 `iami_event_outbox` + `iami_webhook_subscriber`；域服务同事务写事件
  （user/account/membership 共 9 类事件）；`POST /v1/admin/outbox/dispatch` 签名投递
  （HMAC-SHA256，重试退避 30s×2^n → DEAD）；订阅者表维护（events CSV / '*'）
- 数据留存（P2-3）：`POST /v1/admin/retention/anonymize-cancelled` 匿名化注销满 N 天用户
  （昵称头像抹除 + 手机/邮箱/绑定物理删除；默认 90 天，`iam4j.retention.enabled` 默认关）
- OpenAPI：knife4j starter 进 app + 扫描 identity 控制器 → 81 端点 /v3/api-docs + Swagger UI
- 性能基线：`scripts/perf-seed.sql` + `perf-check.sql`；审计 UNION/resolve/深分页实测数字与
  触发式优化线（keyset / pg_trgm / total 缓存）沉淀 `documents/性能基线.md`

### 修复

- 审计投递失败分支显式保持 PENDING 状态（此前依赖 DB 现值，语义不显式）

### 质量

- 新增单测：outbox ×6（含签名头/退避/DEAD）+ retention ×3；后端基线 419
- 实测确认 resolve/batch-import 走 `uk_phone_hash_active` 索引（0.17ms）；记录 bpchar 绑定陷阱

## [v1.5.2] - 2026-08-28

### 新增

- 前端 CI 门禁：`frontend-ci.yml` 两条腿——`verify`（lint+typecheck+369 单测）与 `e2e`（真实后端 jar + PG/Redis 容器 + vite + Playwright 全量 63 例，失败上传产物）
- API-USER-020 `GET /v1/users/resolve?phone=`：手机号解析用户最小视图（userId 字符串化防 JS 精度截断；未注册 data=null 引导走批量导入）；client 门面三实现贯通
- 邀请成员支持输入手机号（前端自动解析为 user_id，未注册给出生动引导）

### 修复

- SDK FcSelect attrs 双透传（根节点与内层 el-select 各挂一份 data-testid）→ `inheritAttrs: false`
- sample 演示应用补 IamUserService.resolveByPhone 桩实现

### 质量

- 人性化循环（见 2fc0cb2）：P0 防丢×2 / P1 提效×4 / P2 打磨×1，SDK 新增 FcCopyable 与 FcDrawer 可否决 beforeClose
- 测试基线：后端 408（identity 331 + app 77）· 前端 369 · Playwright 63/63

## [v1.5.1] - 2026-08-27

第三批优化（平台接入凭证 + token 会话收口）。

### 新增

- 平台接入凭证治理（P1-3）：V8 迁移 `iami_platform_credential`（access_key/scope 白名单/回调域名白名单，secret 只存 SHA-256）；签发/轮换/吊销 API（PLAT-008~011，`@Auditable` hash 链审计归因）；一平台同时仅一张 ACTIVE（部分唯一索引），轮换留 rotated_from_id 链；Platforms 页凭证抽屉——签发表单、一次性 secret 展示+复制、轮换/吊销二次确认
- 敏感操作二次确认（P2-4 前端侧）：用户冻结/解冻、账户启停、实名变更审批通过 增加 ElMessageBox 确认

### 变更

- **P2-4**：控制台 WEB token TTL 7200s → **1800s**（可用 `IAM4J_WEB_TOKEN_TTL` 覆盖）；无 refresh 端点不变，401 由前端拦截清态重登
- e2e：smoke 4 扩展凭证签发→轮换→REVOKED 闭环；smoke 5/6 适配确认框；审计抽屉断言限定 open 态

### 质量

- 后端 404 用例全绿（identity 329 + app 集成 75，迁移表数守卫 26→27）；前端 verify 361/361；Playwright 回归 63/63

## [v1.5.0] - 2026-08-27

竞品对标后的第一、二批优化落地（详见 `documents/竞品对比与优化建议.md` 与 `documents/测试报告.md`）。framework4j 基线 v1.4.1 → **v1.4.2**。

### ⚠️ Breaking（控制台登录契约）

- `POST /v1/auth/login` 请求体的 `roles` 字段**被忽略**（原为客户端自报角色）。
  角色集改由 `iami_operator` 凭证在服务端固定；响应新增 `operator_name`；
  token `uid` claim 从恒 `"0"` 改为真实操作员 ID（审计归因到人）。
- 旧单 `IAM4J_OPERATOR_KEY` 自动播种为 console-admin（全量角色），存量部署与脚本无需改配置即可兼容；多操作员用 `iam4j.auth.operators` 名单。

### 新增

- 操作员凭证体系：V7 迁移 `iami_operator`（SHA-256 存证 / 启停状态 / last_login_at）+ 启动播种 runner + `IamOperatorService`（认证 10204/STATE_CONFLICT 语义、markLogin）
- 统一审计中心：`GET /v1/audit/logs`（账户/实名/成员/平台/控制台五源 UNION 只读，source/action/actor/时间段过滤 + 分页）+ 控制台 AuditCenter 页（过滤、CSV 导出上限 1 万行）
- 控制台统计：`GET /v1/stats/console`（totals + 近 30 天用户增长 + 账户类型分布 + 成员 Top5 账户）+ Dashboard echarts 图表（KPI/折线/环形/条形）
- 批量导出增量游标：`GET /v1/accounts/{id}/members/batch-export?updatedSince=<ISO-8601>`
- 批量导入升级：CSV/TXT 文件上传 + 解析预览（逐行校验标红、有效/无效计数、无有效行禁提交）+ 部分失败明细保留与失败行 CSV 下载 + 模板下载

### 变更

- 前端登录页移除角色下拉（服务端固定角色）；侧栏/Dashboard 新增审计中心入口（PLATFORM_ADMIN 门槛）
- dev mock 补 `/v1/stats/console`、`/v1/audit/logs` 内存数据
- 双语 locale 新增审计/导入/图表词条（completeness 测试守护）

### 质量

- 测试基线：后端 399（identity 324 + app 集成 75）、前端 361、Playwright 回归 63/63（smoke 扩至 8 例：服务端角色、图表 canvas、审计页遍历、导入预览断言）
- 已知修复：MyBatis `<script>` 内裸 `<>` 解析失败；UNION Map 行 TIMESTAMPTZ 的 Timestamp 形态适配；迁移表数守卫 25→26

### 未实施（待人工确认 / 业务拍板）

- Outbox/Webhook 变更事件外发（P1-1）、注销用户 PII 留存策略（P2-3，需业务定留存天数）
