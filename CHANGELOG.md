# Changelog

格式参考 Keep a Changelog；版本号独立于 framework4j（后端框架基线见各条目）。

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

### 未实施（第三批，待人工确认）

- Outbox/Webhook 变更事件外发、平台接入凭证治理、token 会话收口、注销用户 PII 留存策略
