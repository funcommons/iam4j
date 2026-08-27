# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

`iam4j` — Java-based Identity and Access Management (IAM) 系统，identity 子域先行。后端基于 **Spring Boot 3 + Maven 多模块 + framework4j v1.4.1**；前端基于 **benefit4j/frontend 基座**（Vue 3 + TS + Vite + Element Plus + 自研 Fc* SDK 组件库，pnpm 9）。

**框架纪律**：后端必须使用 framework4j v1.4.1，禁止重复建设。framework4j 无法满足的需求，要么自行实现但需人工确认，要么向 framework4j 提 issue 要求其版本更新。

**前端纪律**：前端以 `../benefit4j/frontend` 为基座复制裁剪而来，不从 0 建设。复用页面在原页上按需求更新；新页面找功能/布局最接近的页 COPY 后改造（参考 `src/views/dev/` 演示页与 `documents/前端设计方案.md`）。基座技术能力（SDK 组件库、/dev 演示、主题品牌、i18n、嵌入模式、mock、脏表单守卫、命令面板）全量保留。

## Layout

后端代码与文档全部在 `backend/`：

- `backend/pom.xml` — 聚合父 POM（`iam4j-parent`），在 `backend/` 目录下执行 Maven 命令
- `backend/iam4j-identity` — identity 领域模块（controller / service / mapper / starter）
- `backend/iam4j-app` — 独立服务入口（service / embedded 两种部署模式，Flyway 迁移）
- `backend/iam4j-sample-business-app` — 业务方接入示例
- 设计文档：`backend/iam4j-identity-业务设计.md`、`iam4j-identity接口设计.md`、`iam4j-identity数据库设计.md`、`iam4j-identity.sql`、`iam4j项目技术方案-技术栈.md`、`双模式技术方案.md`、`用户中台设计.docx`

前端在 `frontend/`：

- 控制台五域页面 `src/views/iam/`（用户/账户/账户详情/实名/三方平台 + 工作台）
- SDK 组件库 `src/components/sdk/`（Fc* 系列，含测试）
- `/dev` 演示页 `src/views/dev/`（17 页，新页面改造参考）
- 请求层 `src/api/request.ts`（信封 unwrap / trace / 幂等键 / silent / 401 清态跳登录）
- dev mock：显式开启（`/login?devmock=1`），默认关闭保证 e2e 走真后端

其他：

- `documents/` — 跨端设计文档（`前端设计方案.md`）
- `.claude/skills/` — `fwk4j-*` 为 framework4j 各模块使用规范；`mc-*` 为通用工程规范

## Build, test, and run

```bash
cd backend
mvn compile                       # 编译
mvn test                          # 全部测试（集成测试需本地 PostgreSQL + Redis）
mvn -pl iam4j-app -Dtest='XxxTest#method' test   # 单个测试
```

集成测试依赖本地 PostgreSQL（`localhost:5432`，默认 `admin/test@2026`，schema `iam4j_test`，可用 `DB_USER`/`DB_PASSWORD`/`IAM4J_TEST_DB_URL` 覆盖）与本地 Redis（`localhost:6379`）。

```bash
cd frontend
pnpm install
pnpm dev                          # 开发（9210，/api 代理到 9001）
pnpm verify                       # typecheck + lint + vitest（提交门槛）
pnpm test                         # vitest 单测
pnpm test:e2e                     # Playwright 全量（需后端 9001 + dev server 9210）
pnpm test:e2e:smoke               # 仅冒烟
```

e2e 需后端以 service 模式起在 9001（`IAM4J_OPERATOR_KEY=e2e-operator-key`、`IAM4J_SECURITY_ALLOW_DEFAULT_SECRETS=true`），并 `IAM4J_E2E_OPERATOR_KEY=e2e-operator-key npx playwright test`。

## Notes

- framework4j 依赖位于本地仓库（`~/.m2/repository/fun/commons/...`），版本统一由 `backend/pom.xml` 的 `framework4j.version` 管理（当前 v1.4.1）。
- 前端业务代码遵守基座 lint 规范（`el-input` 带 `fc-input` 类、用 Fc* 组件替代裸 EP 组件）；`src/views/dev/**` 豁免（演示页原样保留上游写法）。
- 文档与注释使用中文。
