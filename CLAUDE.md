# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project overview

`iam4j` — Java-based Identity and Access Management (IAM) 系统，identity 子域先行。后端基于 **Spring Boot 3 + Maven 多模块 + framework4j v1.4.1**。

**框架纪律**：后端必须使用 framework4j v1.4.1，禁止重复建设。framework4j 无法满足的需求，要么自行实现但需人工确认，要么向 framework4j 提 issue 要求其版本更新。

## Layout

后端代码与文档全部在 `backend/`：

- `backend/pom.xml` — 聚合父 POM（`iam4j-parent`），在 `backend/` 目录下执行 Maven 命令
- `backend/iam4j-identity` — identity 领域模块（controller / service / mapper / starter）
- `backend/iam4j-app` — 独立服务入口（service / embedded 两种部署模式，Flyway 迁移）
- `backend/iam4j-sample-business-app` — 业务方接入示例
- 设计文档：`backend/iam4j-identity-业务设计.md`、`iam4j-identity接口设计.md`、`iam4j-identity数据库设计.md`、`iam4j-identity.sql`、`iam4j项目技术方案-技术栈.md`、`双模式技术方案.md`、`用户中台设计.docx`
- `documents/` — 跨端设计文档（`前端设计方案.md`，仿 benefit4j/frontend 结构）
- `.claude/skills/` — `fwk4j-*` 为 framework4j 各模块使用规范；`mc-*` 为通用工程规范

## Build, test, and run

```bash
cd backend
mvn compile                       # 编译
mvn test                          # 全部测试（集成测试需本地 PostgreSQL + Redis）
mvn -pl iam4j-app -Dtest='XxxTest#method' test   # 单个测试
```

集成测试依赖本地 PostgreSQL（`localhost:5432`，默认 `admin/test@2026`，schema `iam4j_test`，可用 `DB_USER`/`DB_PASSWORD`/`IAM4J_TEST_DB_URL` 覆盖）与本地 Redis（`localhost:6379`）。

## Notes

- framework4j 依赖位于本地仓库（`~/.m2/repository/fun/commons/...`），版本统一由 `backend/pom.xml` 的 `framework4j.version` 管理（当前 v1.4.1）。
- 文档与注释使用中文。
