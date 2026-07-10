# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

**This repository is brand new and effectively empty.** There are no commits yet, no source code, and no build configuration (`pom.xml`, `build.gradle`, `package.json`, etc.). All design documents in the root are placeholder files with no content. Do not assume any framework, language, or architecture is in place — confirm with the user before scaffolding.

## Intended purpose (inferred from filenames only)

The directory and file names suggest this is intended to be `iam4j` — a Java-based Identity and Access Management (IAM) system, with the `identity` sub-domain designed first. The `4j` suffix and the presence of an `.idea/` directory imply an IntelliJ-based Java project. **This is an inference, not a stated requirement** — verify with the user before committing to it.

## Root layout

- `iam4j-identity-业务设计.md` — Identity business design (placeholder, empty)
- `iam4j-identity接口设计.md` — Identity API/interface design (placeholder, empty)
- `iam4j-identity数据库设计.md` — Identity database design (placeholder, empty)
- `iam4j-identity.sql` — Identity database schema (placeholder, empty)
- `iam4j项目技术方案-技术栈.md` — Project tech stack proposal (placeholder, empty)
- `.idea/` — IntelliJ project metadata (empty workspace, no `.iml` modules)

All documentation is in Chinese; the intended audience and primary language of code/comments/comments-on-PRs should be confirmed with the user.

## Build, test, and run

There are no build or test commands yet — they will need to be added once a build system is chosen. When the user picks one, document the relevant Maven/Gradle/npm commands (build, single-test, run, lint) here.

## Conventions to confirm before writing code

Since the project is greenfield, clarify the following with the user before generating code:

- Build system (Maven vs. Gradle) and Java version
- Web framework (Spring Boot is the most common choice for Java IAM, but not assumed)
- Persistence layer and database (the `iam4j-identity.sql` filename suggests relational, but the DBMS is undecided)
- Package root naming (e.g., `com.mchuan.iam4j.*` vs. something else)
- Coding standards (checkstyle/spotless, formatter config, test framework)

Do not invent these defaults — the design documents in the root are the authoritative source once they are filled in, and they currently are not.
