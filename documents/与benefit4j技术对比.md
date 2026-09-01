# 与 benefit4j 技术对比及借鉴落地（v1.7.0 时点）

> 对比基线：benefit4j@main（framework4j v1.5.1）vs iam4j@v1.7.0（framework4j v1.5.1，本轮对齐）。

## 一、借鉴落地状态（本轮"都做"执行结果）

| # | 借鉴项 | 来源 | 状态 | 落点 |
|---|--------|------|------|------|
| 1 | 出站签名对齐 mc-java-security §6（SignatureUtil.buildStringToSign/sign，BASE64 + 常量时间比较） | fwk4j-signature（benefit4j AuthenticatedHttpTransport 用法） | ✅ R1 | IamOutboxServiceImpl；头改 X-Access-Key/X-Timestamp/X-Nonce/X-Signature |
| 2 | Outbox CAS 条件更新防并发重复投递 | benefit4j OutboxPublisher | ✅ R1 | IamEventOutboxMapper.claimForDispatch |
| 3 | Outbox 可选内置 @Scheduled（fixedDelay 配置化） | 同上 | ✅ R1 | IamOutboxInternalScheduler（internal-scheduler=true 才注册） |
| 4 | 平台凭证运行时闭环：SecretProvider + 入站验签 | benefit4j BenefitTenantSecretProvider | ✅ R2 | PlatformCredentialSecretProvider + /v1/platform/**（@RequiresSignature） |
| 5 | 凭证密钥可逆存储（HMAC 验签需还原） | benefit4j EncryptedFieldTypeHandler 模式 | ✅ R2 | V11 secret_encrypted（AES-GCM/kms，与 phone 加密同栈） |
| 6 | refresh token 单飞 + 401 重放 | benefit4j frontend request.ts | ✅ R3 | 后端 RefreshTokenService.generateTokenPair + /v1/auth/refresh；前端单飞重放 |
| 7 | framework4j v1.5.1 升级（tenant 模块可用） | benefit4j 已在用 | ✅ R4 | pom 版本对齐；多租户功能启用与否留待路线图 |
| 8 | 独立 `it` 集成测试模块 | benefit4j-it | ❌ 不采纳 | 反模式：iam4j 的集成测试测的是 app 装配体（Flyway 链/控制器/拦截器）；拆出需复制 Application+yml 引漂移。benefit4j 能拆因其 starter 自含业务、app 极薄 |

## 二、结构性差异（保持，非差距）

| 维度 | benefit4j | iam4j | 说明 |
|------|-----------|-------|------|
| 定位 | 权益/计量业务中台（CIAM 向） | 身份主数据中台（S2S；认证/权限边界外） | 业务设计决策 |
| 认证 | 租户认证模板 + refresh | operator 凭证 + refresh（本轮补齐） | refresh 为本轮借鉴项 |
| 多租户 | framework4j-tenant | 未启用（升级后可用） | 模块在 classpath，启用需路线图决策 |
| CI | 无 | backend-ci + frontend-ci（含 Playwright 全量） | iam4j 领先 |
| 前端 | 同基座（依赖逐版本一致） | + api 层单测 15 例 + 覆盖率门禁 + 可观测性守卫测试 | 基座复用成果 |
| OpenAPI | 未启用 | knife4j 81 端点活 | iam4j 领先 |
| 性能基线 | 无 | documents/性能基线.md（10w 级实测） | iam4j 领先 |

## 三、遗留跟进

- framework4j-tenant 实际启用（建租户表 + @TenantDomain 接入）——待多租户路线图
- outbox 两项目事件契约最终统一（建议下游统一走 mc-java-security §6 + SCIM 语义）
