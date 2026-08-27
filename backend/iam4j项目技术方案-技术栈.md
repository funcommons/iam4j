# iam4j 项目技术方案 - 技术栈

> **配套文档**：`iam4j-identity-业务设计.md`（业务设计） + 本文档（技术实现）
> **目标读者**：架构师、后端开发、运维
> **核心目标**：`iam4j-identity` 既能作为 Spring Boot Starter 嵌入单体应用，也能独立部署为微服务，**同一份代码、零修改、仅配置切换**

---

## 一、整体架构

### 1.1 业务定位回顾

```
完整 IAM 体系
├─ iam4j-identity    ← 身份数据（本项目）  用户/账户/成员关系
├─ iam4j-auth        ← 认证（未来扩展）   登录/Token/OAuth
├─ iam4j-authz       ← 授权（未来扩展）   RBAC/Policy
└─ iam4j-audit       ← 审计（未来扩展）   操作日志
```

**本项目 = `iam4j-identity`**，专注身份数据管理。

### 1.2 双模式部署架构

```
┌──────────────────────────────────────────────────────────────┐
│                    业务方应用（任意 Java 应用）                  │
│                                                              │
│  ┌────────────────────────────────────────────────────┐    │
│  │           引入 iam4j-spring-boot-starter           │    │
│  │                                                    │    │
│  │   @Autowired                                       │    │
│  │   private UserService userService;                 │    │
│  │                                                    │    │
│  │   ┌──────────────────────────────────────┐         │    │
│  │   │  模式 A: embedded（嵌入式）         │         │    │
│  │   │  - 直接调用 Java 方法                │         │    │
│  │   │  - 无网络开销                        │         │    │
│  │   │  - 性能最优                          │         │    │
│  │   └──────────────────────────────────────┘         │    │
│  │                                                    │    │
│  │   ┌──────────────────────────────────────┐         │    │
│  │   │  模式 B: service（独立服务）         │         │    │
│  │   │  - Feign 客户端代理                  │         │    │
│  │   │  - HTTP 调用                        │         │    │
│  │   │  - S2S Token 鉴权                   │         │    │
│  │   └──────────────────────────────────────┘         │    │
│  └────────────────────────────────────────────────────┘    │
└──────────────────────────────────────────────────────────────┘

模式 A（embedded）：业务方同进程，直接调用
模式 B（service）  ：业务方 → HTTP → iam4j-identity 独立服务
```

**核心承诺**：业务方代码完全一致，仅配置文件不同。

### 1.3 Maven 多模块结构

```
iam4j/                                              ← 父项目
├── pom.xml                                         ← 父 POM（依赖管理）
│
├── iam4j-common/                                   ← 公共基础
│   ├── iam4j-common-model                         ← 通用领域模型基类、枚举
│   ├── iam4j-common-util                          ← 工具类（加密、ID 生成）
│   └── iam4j-common-constant                      ← 常量、错误码
│
├── iam4j-identity/                                 ← 身份数据（本项目核心）
│   ├── iam4j-identity-model                       ← User/Account/Membership 模型
│   ├── iam4j-identity-api                         ← Service 接口、DTO
│   ├── iam4j-identity-service                     ← 通用基础设施（缓存/事件/审计）
│   └── iam4j-identity-core                        ← 业务实现
│
├── iam4j-realname/                                 ← 实名（独立域，可选）
│   ├── iam4j-realname-model
│   ├── iam4j-realname-api
│   └── iam4j-realname-core                        ← 含企业实名变更
│
├── iam4j-thirdparty/                               ← 三方平台绑定（独立域，可选）
│   ├── iam4j-thirdparty-model
│   ├── iam4j-thirdparty-api
│   └── iam4j-thirdparty-core
│
├── iam4j-spring-boot-starter/                      ← 自动装配（双模式核心）
│
├── iam4j-web/                                      ← Web 层（Controller、DTO、Feign）
│
└── iam4j-app/                                      ← 独立服务启动模块
```

### 1.4 模块依赖图

```
        iam4j-common-model
                ▲
                │
        iam4j-common-util
                ▲
                │
        iam4j-common-constant
                ▲
                │
        iam4j-identity-model
                ▲
                │
        iam4j-identity-api
                ▲
                │
        iam4j-identity-service
                ▲
                │
        iam4j-identity-core ─────┐
                ▲                │
                │                │
   ┌────────────┴─────────┐     │
   │                      │     │
iam4j-realname      iam4j-thirdparty
   │                      │
   └──────────┬───────────┘
              │
       iam4j-spring-boot-starter
              │
       iam4j-web (可选)
              │
         iam4j-app
```

**依赖原则**：
- ✅ 单向依赖，下层不依赖上层
- ✅ `model` 是最底层（零依赖）
- ✅ `core` 是核心实现层
- ✅ `starter` / `web` / `app` 是部署层

### 1.5 framework4j 来源说明

> ✅ **依赖来源**：本项目使用的 framework4j 通过 **JitPack** 引入（与 `fwk4j-sdk` Skill 同步规范）。
>
> **Maven 坐标统一前缀**：`com.github.funcommons.framework4j:framework4j-*`
> **版本号格式**：`vX.Y.Z`（JitPack 强制带 `v` 前缀，例 `v1.0.0`）
>
> **仓库声明**（在根 reactor `pom.xml` 与 `iam4j-spring-boot-starter/pom.xml` 加入）：
> ```xml
> <repositories>
>     <repository>
>         <id>jitpack.io</id>
>         <url>https://jitpack.io</url>
>     </repository>
> </repositories>
> ```
>
> 全量模块清单及映射关系见 §2.11。
>
> 📌 调用 `/fwk4j-sdk` Skill 时引入方式以 Skill 内容为准（Skill 即权威），本节与 Skill 保持同步。

---

## 二、技术栈选型

### 2.1 核心框架

| 组件 | 版本 | 选型理由 |
|------|------|---------|
| **JDK** | 17 LTS | 长期支持、Records/Sealed/Pattern Matching 等现代特性 |
| **Spring Boot** | 3.2.x | 生态最广、自动装配成熟、双模式条件装配原生支持 |
| **Spring Framework** | 6.1.x | 与 Spring Boot 3.2 配套 |
| **构建工具** | Maven 3.9+ | 多模块管理成熟、与 Spring 生态配合好 |

### 2.2 持久化层

| 组件 | 版本 | 选型理由 |
|------|------|---------|
| **PostgreSQL** | 16+ | 主数据库、JSONB 原生支持、GIN 索引、部分唯一索引、`BYTEA` 字段加密存储；与 `iam4j-identity数据库设计.md` + `iam4j-identity.sql` 方言一致 |
| **MyBatis-Plus** | 3.5.5+ | 国内主流、CRUD 增强、乐观锁、租户插件；对 PostgreSQL JSONB / 自定义 TypeHandler 支持完善 |
| **Druid** | 1.2.20+ | 阿里出品、连接池监控 SQL、防火墙 |
| **HikariCP** | Spring Boot 默认 | 备选（Druid 不合适时） |

> ⚠️ **Spring Boot 3.x 关键差异**：必须使用 `com.alibaba:druid-spring-boot-3-starter`，**非** `druid-spring-boot-starter`（后者只兼容 Spring Boot 2.x）。

**为什么 MyBatis-Plus 而不是 JPA**：
- 国内项目主流
- 复杂 SQL 灵活（实名变更、双验等）
- 字段加密、JSON 字段处理方便
- 团队技术栈延续性

### 2.3 缓存层

| 组件 | 版本 | 用途 |
|------|------|------|
| **Redis** | 7.x | 分布式缓存、分布式锁、Session |
| **Redisson** | 3.23+ | 分布式锁、限流、延迟队列 |
| **Caffeine** | 3.1+ | 本地缓存（L1） |

**多级缓存架构**：
```
L1: Caffeine（本地，TTL 5 分钟）
   ↓ miss
L2: Redis（分布式，TTL 30 分钟）
   ↓ miss
DB: PostgreSQL 16+（持久化）
```

### 2.4 消息队列

| 组件 | 版本 | 用途 |
|------|------|------|
| **RocketMQ** | 5.x | 领域事件发布（用户创建、实名变更、账户升级） |
| **Kafka** | 3.x | 备选（如果已有 Kafka 集群） |

**为什么需要 MQ**：
- 缓存失效广播
- 审计日志异步写入
- 跨服务事件通知（认证服务订阅用户创建事件）

### 2.5 安全与加密

> 本节原计划使用 Spring Security Crypto / Bouncy Castle / Hutool Crypto 三套自研方案，**已废弃**。所有加密 / 脱敏 / 哈希均迁入 framework4j 的官方实现：

| 能力 | 替代组件 | 坐标 |
|------|---------|------|
| AES-256-GCM 字段加密（DB 层） | **`com.github.funcommons.framework4j:framework4j-sensitive`** v1.0.0 | `@TableField(typeHandler = EncryptedFieldTypeHandler.class)` |
| 字段脱敏（API 层，6 规则 + CUSTOM） | **`com.github.funcommons.framework4j:framework4j-sensitive`** v1.0.0 | `@Sensitive(SensitiveRule.PHONE / ID_CARD / ...)` |
| SHA-256 哈希（手机号 / 证件号 索引） | JDK `MessageDigest.getInstance("SHA-256")` 或 `framework4j-sensitive` 工具类 | 业务侧 Tool |
| JWT / Refresh Token 签发与校验 | **`com.github.funcommons.framework4j:framework4j-accesstoken`** v1.0.0 | `@RequiresToken("S2S")` |
| API 限流（Lua 滑动窗口） | **`com.github.funcommons.framework4j:framework4j-rate-limit`** v1.0.0 | `@RateLimit` |
| 防重放 / 幂等键 | **`com.github.funcommons.framework4j:framework4j-idempotency`** v1.0.0 | `Idempotency-Key` Header |

> ❌ **不再引入**：`spring-security-crypto`、`bouncycastle`、`hutool-crypto`、`hutool-jwt` 等任何自研加密依赖。

**敏感字段加密规则**：
- 身份证号 / 手机号 / 信用代码 → **AES-256-GCM**（`framework4j-sensitive` 默认）
- 配套 **SHA-256 哈希索引**用于精确查找（DB 列 `*_hash CHAR(64)`）
- 密钥在配置文件由 KMS 注入，**禁止硬编码**

### 2.6 数据库迁移

| 组件 | 版本 | 用途 |
|------|------|------|
| **Flyway** | 9.x | 数据库 schema 版本管理 |
| **Liquibase** | 4.x | 备选（更强大的回滚） |

**选型**：**Flyway**（更轻量、社区活跃）

### 2.7 接口文档

| 组件 | 版本 | 用途 |
|------|------|------|
| **springdoc-openapi** | 2.3+ | OpenAPI 3 文档（替代 Springfox） |
| **Knife4j** | 4.4+ | Swagger UI 增强（国产） |

### 2.8 可观测性

| 组件 | 版本 | 用途 |
|------|------|------|
| **Micrometer** | 1.12+ | Metrics 抽象（对接 Prometheus） |
| **Logback** | 默认 | 日志框架（JSON 结构化） |
| **MDC** | SLF4J 内置 | 链路追踪上下文 |
| **SkyWalking** | 9.x | 分布式追踪（生产环境） |

### 2.9 测试

| 组件 | 版本 | 用途 |
|------|------|------|
| **JUnit 5** | 5.10+ | 单元测试 |
| **Mockito** | 5.x | Mock 框架 |
| **Testcontainers** | 1.19+ | 集成测试（PostgreSQL 16 / Redis 7 容器化） |
| **Spring Boot Test** | 3.2.x | 集成测试支持 |

### 2.10 工具库

| 组件 | 版本 | 用途 |
|------|------|------|
| **Lombok** | 1.18+ | 简化 Java 代码 |
| **MapStruct** | 1.5+ | DTO 转换（编译期） |
| **Hutool** | 5.8+ | 工具集（时间、HTTP、杂项）— **不再用于加密/解密**（加密统一走 framework4j-sensitive） |
| **Guava** | 32+ | 集合、缓存、本地工具 |

### 2.11 framework4j 全量替换映射表（基线）

> 本项目所有基础设施（加密 / 缓存 / 限流 / 幂等 / 审计 / S2S / 分布式 ID / DataSource / SQL 追踪 / 时间 / 响应信封 / 错误码）**全部迁入 framework4j**，**不再自研**。
>
> ✅ **依赖来源**：JitPack（`https://jitpack.io`），非 Maven Central。详见 §1.5。详细映射如下：

| 原自研 / 第三方组件（已废弃） | framework4j 模块 | Maven 坐标 |
|---|---|---|
| 自研 `AesGcmCryptoService`（§5.1） | `framework4j-sensitive` | `com.github.funcommons.framework4j:framework4j-sensitive:v1.0.0` |
| `spring-security-crypto` / `bouncycastle` / `hutool-crypto` | `framework4j-sensitive` | `com.github.funcommons.framework4j:framework4j-sensitive:v1.0.0` |
| 自研 `CacheService` / `RedisCacheService` / `CaffeineCacheService`（§4.3） | `framework4j-cache` | `com.github.funcommons.framework4j:framework4j-cache:v1.0.0` |
| 隐含 `MultiRedisManager` | `framework4j-redis` | `com.github.funcommons.framework4j:framework4j-redis:v1.0.0` |
| 自研 Snowflake ID 生成 | `framework4j-id` | `com.github.funcommons.framework4j:framework4j-id:v1.0.0` |
| 自研 `AuditLogger`（§4.3） | `framework4j-audit` | `com.github.funcommons.framework4j:framework4j-audit:v1.0.0` |
| 自研 `S2SAuthInterceptor`（§5.2） | `framework4j-accesstoken` | `com.github.funcommons.framework4j:framework4j-accesstoken:v1.0.0` |
| 接口 71 API 要求的 `Idempotency-Key` | `framework4j-idempotency` | `com.github.funcommons.framework4j:framework4j-idempotency:v1.0.0` |
| 接口"按服务实例限流" | `framework4j-rate-limit` | `com.github.funcommons.framework4j:framework4j-rate-limit:v1.0.0` |
| 6 字段 `ApiResponse` 信封（接口 1.4） | `framework4j-web` | `com.github.funcommons.framework4j:framework4j-web:v1.0.0` |
| `ApiCode` 错误码（接口 5.1） | `framework4j-api` | `com.github.funcommons.framework4j:framework4j-api:v1.0.0` |
| SQL 注释注入 trace_id | `framework4j-sql-tracing` | `com.github.funcommons.framework4j:framework4j-sql-tracing:v1.0.0` |
| 多 DataSource（隐含预留） | `framework4j-datasource` | `com.github.funcommons.framework4j:framework4j-datasource:v1.0.0` |
| `OffsetDateTime` / 毫秒时间戳序列化 | `framework4j-datetime` | `com.github.funcommons.framework4j:framework4j-datetime:v1.0.0` |
| HMAC 签名（`framework4j-signature`） | — | **不引入**（接口设计 §1.2 仅用 JWT，不需 HMAC） |
| Umbrella（如需一次引入） | `framework4j-all` | `com.github.funcommons.framework4j:framework4j-all:v1.0.0` |

> ⚠️ **依赖版本管理**：以上 13 个 framework4j artifact **统一锁定 `v1.0.0`**，在父 POM `<properties>` 通过 `<framework4j.version>v1.0.0</framework4j.version>` 集中管控，子模块依赖不写死版本号。

---

## 三、双模式实现原理

### 3.1 核心设计思想

```
业务代码  ────────┐
                  │  完全一致
Service 实现 ─────┤
                  │
自动装配 ─────────┴──→ 根据 iam4j.mode 加载不同配置
                              │
              ┌───────────────┴───────────────┐
              │                               │
        mode=embedded                   mode=service
              │                               │
    暴露为 Java Bean                暴露为 REST API + Feign
    业务方 @Autowired               业务方 @Autowired（透明）
```

**关键技术**：
- Spring Boot **条件装配**（`@ConditionalOnProperty`）
- Spring Boot **自动装配**（`AutoConfiguration.imports`）
- **接口优先**（业务方依赖接口，实现可替换）
- **Feign 客户端伪装**（远程调用伪装成本地方法）

### 3.2 双模式配置文件

**模式 A：单体应用（embedded）**：
```yaml
# business-app/src/main/resources/application.yml
spring:
  application:
    name: order-service
  datasource:
    url: jdbc:mysql://localhost:3306/order_db
    username: ${DB_USER}
    password: ${DB_PASSWORD}

iam4j:
  mode: embedded                           # ← 关键配置：嵌入式
  datasource:
    url: jdbc:mysql://localhost:3306/iam_db
    username: ${DB_USER}
    password: ${DB_PASSWORD}
  mybatis-plus:
    mapper-locations: classpath*:iam4j/mapper/**/*.xml
```

**模式 B：独立服务（service）**：
```yaml
# iam4j-app/src/main/resources/application.yml
spring:
  application:
    name: iam4j-identity
  datasource:
    url: jdbc:mysql://localhost:3306/iam_db
    username: ${DB_USER}
    password: ${DB_PASSWORD}

iam4j:
  mode: service                            # ← 关键配置：独立服务
  server:
    port: 8080
  s2s:
    enabled: true
    token-header: Authorization
    trust-services:
      - order-service
      - marketing-service
  mybatis-plus:
    mapper-locations: classpath*:iam4j/mapper/**/*.xml
```

```yaml
# business-app/src/main/resources/application.yml（消费方）
spring:
  application:
    name: order-service

iam4j:
  mode: service
  client:
    base-url: http://iam4j-identity:8080
    connect-timeout: 3000
    read-timeout: 10000
  s2s:
    token: ${IAM4J_S2S_TOKEN}
    service-name: order-service
```

### 3.3 业务代码：完全一致

**业务方代码**（不关心部署模式）：
```java
@Service
public class OrderService {
    
    @Autowired
    private UserService userService;        // 可能是本地 Bean，也可能是 Feign 代理
    
    public Order createOrder(Long userId) {
        // 业务逻辑：直接调 Java 方法，调用方式透明
        User user = userService.getById(userId);
        if (user == null) {
            throw new UserNotFoundException(userId);
        }
        return orderRepository.save(new Order(user));
    }
}
```

### 3.4 自动装配：条件加载

**`Iam4jCoreAutoConfiguration`**（两种模式都加载）：
```java
@AutoConfiguration
@EnableConfigurationProperties(Iam4jProperties.class)
public class Iam4jCoreAutoConfiguration {
    
    @Bean
    @ConditionalOnMissingBean
    public DataSource iam4jDataSource(Iam4jProperties props) {
        return DataSourceBuilder.create()
            .url(props.getDatasource().getUrl())
            .username(props.getDatasource().getUsername())
            .password(props.getDatasource().getPassword())
            .build();
    }
    
    @Bean
    @ConditionalOnMissingBean
    public SqlSessionFactory iam4jSqlSessionFactory(DataSource dataSource) throws Exception {
        SqlSessionFactoryBean factory = new SqlSessionFactoryBean();
        factory.setDataSource(dataSource);
        factory.setMapperLocations(
            new PathMatchingResourcePatternResolver()
                .getResources("classpath*:iam4j/mapper/**/*.xml")
        );
        return factory.getObject();
    }
    
    @Bean
    @ConditionalOnMissingBean
    public UserRepository userRepository(SqlSessionFactory factory) {
        return new UserRepositoryImpl(factory);
    }
    
    @Bean
    @ConditionalOnMissingBean
    public UserServiceImpl userServiceImpl(UserRepository repo, /* ... */) {
        return new UserServiceImpl(repo, /* ... */);
    }
    
    // 类似的：AccountServiceImpl / MembershipServiceImpl
}
```

**`Iam4jEmbeddedAutoConfiguration`**（仅 embedded 模式加载）：
```java
@AutoConfiguration
@ConditionalOnProperty(prefix = "iam4j", name = "mode", 
                       havingValue = "embedded", matchIfMissing = true)
@Import(Iam4jCoreAutoConfiguration.class)
public class Iam4jEmbeddedAutoConfiguration {
    
    // 把 ServiceImpl 暴露为 Service 接口（业务方可直接 @Autowired）
    @Bean
    @Primary
    public UserService userService(UserServiceImpl impl) {
        return impl;
    }
    
    @Bean
    @Primary
    public AccountService accountService(AccountServiceImpl impl) {
        return impl;
    }
    
    @Bean
    @Primary
    public MembershipService membershipService(MembershipServiceImpl impl) {
        return impl;
    }
}
```

**`Iam4jServiceAutoConfiguration`**（仅 service 模式加载）：
```java
@AutoConfiguration
@ConditionalOnProperty(prefix = "iam4j", name = "mode", havingValue = "service")
@Import(Iam4jCoreAutoConfiguration.class)
public class Iam4jServiceAutoConfiguration {
    
    // ========== 服务端：暴露 Controller ==========
    
    @Bean
    public UserController userController(UserServiceImpl impl) {
        return new UserController(impl);
    }
    
    @Bean
    public AccountController accountController(AccountServiceImpl impl) {
        return new AccountController(impl);
    }
    
    @Bean
    public S2SAuthInterceptor s2sAuthInterceptor(Iam4jProperties props) {
        return new S2SAuthInterceptor(props.getS2s());
    }
    
    @Bean
    public WebMvcConfigurer webMvcConfigurer(S2SAuthInterceptor interceptor) {
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                registry.addInterceptor(interceptor)
                    .addPathPatterns("/api/**");
            }
        };
    }
    
    // ========== 消费端：Feign 客户端代理（如果在业务方） ==========
    // 注意：这部分通常在业务方项目中，不在 iam4j-app 中
    
    @Bean
    public Iam4jFeignClient iam4jFeignClient(Iam4jProperties props) {
        return Feign.builder()
            .requestInterceptor(new S2STokenInterceptor(props.getS2s()))
            .target(Iam4jFeignClient.class, props.getClient().getBaseUrl());
    }
    
    // 消费端：通过 Feign 暴露的 Service 代理
    @Bean
    @Primary
    public UserService userService(Iam4jFeignClient client) {
        return new UserServiceRemote(client);
    }
    
    @Bean
    @Primary
    public AccountService accountService(Iam4jFeignClient client) {
        return new AccountServiceRemote(client);
    }
}
```

### 3.5 Spring Boot 自动装配注册

```java
// META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
com.fun.commons.iam4j.autoconfigure.Iam4jCoreAutoConfiguration
com.fun.commons.iam4j.autoconfigure.Iam4jEmbeddedAutoConfiguration
com.fun.commons.iam4j.autoconfigure.Iam4jServiceAutoConfiguration
```

**加载顺序**：
1. `Iam4jCoreAutoConfiguration` 总是加载（提供 DataSource、Mapper、ServiceImpl）
2. 根据 `iam4j.mode` 选择：
   - `embedded` → 加载 `Iam4jEmbeddedAutoConfiguration`
   - `service` → 加载 `Iam4jServiceAutoConfiguration`

---

## 四、关键模块设计

### 4.1 `iam4j-identity-model`（领域模型层）

**职责**：定义所有领域对象，纯 POJO，无框架依赖。

```java
// 包路径: com.fun.commons.iam4j.identity.model.entity
package com.fun.commons.iam4j.identity.model.entity;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {
    private Long id;
    private String nickname;
    private String avatarUrl;
    private UserStatus status;
    private Long defaultAccountId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Boolean isDeleted;
}

public enum UserStatus {
    ACTIVE, FROZEN, CANCELLED
}

// 值对象
@Data
public class Phone {
    private Long id;
    private Long userId;
    private String phoneHash;          // SHA-256 哈希（用于查询）
    private byte[] phoneEncrypted;     // AES 加密（用于解密）
    private Boolean isPrimary;
}

@Data
public class Email {
    private Long id;
    private Long userId;
    private String email;
    private Boolean isPrimary;
}

// 账户
@Data
public class Account {
    private Long id;
    private String name;
    private AccountType type;          // PERSONAL / ENTERPRISE
    private AccountStatus status;
    private LocalDateTime createdAt;
}

public enum AccountType {
    PERSONAL, ENTERPRISE  // 预留扩展：FAMILY, CLASS
}

public enum AccountStatus {
    ACTIVE, FROZEN, CANCELLED
}

// 成员关系
@Data
public class Membership {
    private Long id;
    private Long accountId;
    private Long userId;
    private Long roleId;
    private MembershipStatus status;
    private LocalDateTime joinedAt;
    private LocalDateTime leftAt;
}

public enum MembershipStatus {
    PENDING, ACTIVE, SUSPENDED, REMOVED, REJECTED
}
```

**包结构**：
```
com.fun.commons.iam4j.identity.model
├── entity
│   ├── User.java
│   ├── Account.java
│   ├── Membership.java
│   ├── AccountRole.java
│   ├── ThirdPartyPlatform.java
│   └── ThirdPartyBind.java
├── valueobject
│   ├── Phone.java
│   ├── Email.java
│   └── Address.java
├── enums
│   ├── UserStatus.java
│   ├── AccountType.java
│   ├── MembershipStatus.java
│   └── RealNameStatus.java
└── event
    ├── UserCreatedEvent.java
    ├── AccountUpgradedEvent.java
    └── MembershipChangedEvent.java
```

**依赖**（极简）：
```xml
<dependencies>
    <dependency>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
    </dependency>
    <dependency>
        <groupId>com.fasterxml.jackson.core</groupId>
        <artifactId>jackson-annotations</artifactId>
    </dependency>
</dependencies>
```

### 4.2 `iam4j-identity-api`（API 定义层）

**职责**：定义 Service 接口、DTO、异常、常量。

```java
// Service 接口
public interface UserService {
    User createUser(CreateUserRequest req);
    User getById(Long id);
    void updateNickname(Long id, String nickname);
    void freeze(Long id);
    void cancel(Long id);
    List<Account> getUserAccounts(Long userId);
    // ...
}

// 请求 DTO
@Data
public class CreateUserRequest {
    @NotBlank
    @Size(max = 30)
    private String nickname;
    
    @NotBlank
    @Pattern(regexp = "^1[3-9]\\d{9}$")
    private String phone;
    
    private String avatarUrl;
}

// 响应 DTO
@Data
public class UserDTO {
    private Long id;
    private String nickname;
    private String phoneMasked;        // 脱敏：138****1234
    private String avatarUrl;
    private String status;
    private Long defaultAccountId;
    private LocalDateTime createdAt;
}

// 业务异常
public class UserNotFoundException extends RuntimeException {
    private final Long userId;
    public UserNotFoundException(Long userId) {
        super("用户不存在: " + userId);
        this.userId = userId;
    }
}

// 常量
public final class UserConstants {
    public static final int NICKNAME_MAX_LENGTH = 30;
    public static final int PHONE_MAX_BIND_PER_USER = 5;
    public static final int DEFAULT_AVATAR_COUNT = 1;
    private UserConstants() {}
}
```

**包结构**：
```
com.fun.commons.iam4j.identity.api
├── service
│   ├── UserService.java
│   ├── AccountService.java
│   └── MembershipService.java
├── dto
│   ├── request
│   └── response
├── exception
│   ├── UserNotFoundException.java
│   ├── AccountAlreadyExistsException.java
│   └── ...
└── constant
    ├── UserConstants.java
    └── AccountConstants.java
```

### 4.3 `iam4j-identity-service`（基础设施层）

> ⚠️ **职责变更**：本节**原计划自研 4 套抽象**（`AbstractCrudService` / `CacheService` / `EventPublisher` / `AuditLogger`），**已全部废弃并迁入 framework4j**。本模块**不再提供任何自研基础设施抽象**，仅作为业务 Service 接口的导出层（re-export `iam4j-identity-api` + `iam4j-identity-core`，供上游 starter / app 引入）。

**接入点（统一改用 framework4j 注解）**：

| 业务场景 | 写法 | 来源 |
|---|---|---|
| CRUD | `extends ServiceImpl<UserMapper, User>` (MyBatis-Plus 内置) | MyBatis-Plus |
| 多级缓存读 | `@CacheableGet(prefix="user", key="#id")` 注解 或 `cacheService.get(...)` 编程式 | `framework4j-cache` |
| 写后失效 | `@CacheableEvict(prefix="user", key="#id")` | `framework4j-cache` |
| 防重放 | 客户端 Header `Idempotency-Key: <UUIDv4>`（自动 409 DUPLICATE_SUBMIT） | `framework4j-idempotency` |
| 限流 | `@RateLimit(limit=100, window="1m", scope="ip")` | `framework4j-rate-limit` |
| 审计 | `@Auditable(action="CREATE_USER", targetType="user", targetIdSpel="#user.id")` | `framework4j-audit` |
| S2S 鉴权 | `@RequiresToken("S2S")` | `framework4j-accesstoken` |
| 字段脱敏 | `@Sensitive(SensitiveRule.PHONE)` on DTO field | `framework4j-sensitive` |
| 字段加密 | `@TableField(typeHandler = EncryptedFieldTypeHandler.class)` on DO | `framework4j-sensitive` |
| 统一响应 | `return ApiResponse.success(data);` | `framework4j-web` |
| 业务异常 | `throw new BizException(ApiCode.NOT_FOUND);` | `framework4j-api` |

**RocketMQ 事件**：属于业务基础设施，**不在 framework4j 范围**。后续由业务模块按需引入，业务侧自行封装 `EventBus` 抽象。

### 4.4 `iam4j-identity-core`（核心实现层）

**职责**：业务编排、事务管理、领域逻辑。

```java
@Service
@Slf4j
public class UserServiceImpl extends AbstractCrudService<User, Long> 
    implements UserService {
    
    @Autowired
    private UserRepository userRepository;
    
    @Autowired
    private PhoneRepository phoneRepository;
    
    @Autowired
    private EventPublisher eventPublisher;
    
    @Autowired
    private AuditLogger auditLogger;
    
    @Autowired
    private CryptoService cryptoService;
    
    @Override
    @Transactional(rollbackFor = Exception.class)
    public User createUser(CreateUserRequest req) {
        // 1. 参数校验
        validateRequest(req);
        
        // 2. 业务规则检查
        if (userRepository.existsByPhoneHash(hashPhone(req.getPhone()))) {
            throw new PhoneAlreadyBoundException(req.getPhone());
        }
        
        // 3. 创建用户
        User user = User.builder()
            .nickname(req.getNickname())
            .avatarUrl(req.getAvatarUrl() != null ? req.getAvatarUrl() : DEFAULT_AVATAR)
            .status(UserStatus.ACTIVE)
            .createdAt(LocalDateTime.now())
            .updatedAt(LocalDateTime.now())
            .isDeleted(false)
            .build();
        userRepository.insert(user);
        
        // 4. 绑定手机（加密）
        Phone phone = Phone.builder()
            .userId(user.getId())
            .phoneHash(hashPhone(req.getPhone()))
            .phoneEncrypted(cryptoService.encrypt(req.getPhone()))
            .isPrimary(true)
            .build();
        phoneRepository.insert(phone);
        
        // 5. 创建个人号
        Account personalAccount = Account.builder()
            .name(user.getNickname() + "的个人号")
            .type(AccountType.PERSONAL)
            .status(AccountStatus.ACTIVE)
            .createdAt(LocalDateTime.now())
            .build();
        accountRepository.insert(personalAccount);
        
        // 6. 设置默认账户
        user.setDefaultAccountId(personalAccount.getId());
        userRepository.updateById(user);
        
        // 7. 创建所有者成员关系
        Membership membership = Membership.builder()
            .accountId(personalAccount.getId())
            .userId(user.getId())
            .roleId(OWNER_ROLE_ID)
            .status(MembershipStatus.ACTIVE)
            .joinedAt(LocalDateTime.now())
            .build();
        membershipRepository.insert(membership);
        
        // 8. 失效缓存
        cacheService.evict("user:" + user.getId());
        
        // 9. 发领域事件
        eventPublisher.publishAsync(new UserCreatedEvent(user.getId(), Instant.now()));
        
        // 10. 审计日志
        auditLogger.log("user.create", null, null, user);
        
        return user;
    }
    
    @Override
    public User getById(Long id) {
        // 走 AbstractCrudService 的缓存逻辑
        return super.getById(id);
    }
    
    @Override
    protected User doGetById(Long id) {
        return userRepository.selectById(id);
    }
    
    // ... 其他方法实现
}
```

---

## 五、安全设计

### 5.1 敏感字段加密

> ⚠️ **本节原自研的 `AesGcmCryptoService` 已废弃**。所有加密 / 哈希均迁入 `framework4j-sensitive`（`fun.commons:framework4j-sensitive:1.0.0`）。

**用法（DO 层字段加密）**：

```java
@TableName("iami_user_phone")
public class UserPhoneDO {
    @TableField(typeHandler = EncryptedFieldTypeHandler.class)
    private byte[] phoneEncrypted;   // 明文 ↔ AES-256-GCM 密文 自动转换
}
```

**用法（API 层字段脱敏）**：

```java
public class UserVO {
    @Sensitive(SensitiveRule.PHONE)        private String phone;        // 138****5678
    @Sensitive(SensitiveRule.ID_CARD)      private String idCard;       // 110101********1234
    @Sensitive(SensitiveRule.CUSTOM, pattern = "2,2,4")
    private String orderNo;                                              // AB****GH
}
```

**配置**：

```yaml
framework4j:
  sensitive:
    enabled: true
    encryption-key: ${IAM4J_AES_KEY}   # 必须 ≥ 32 字符；生产从 KMS 取
```

**禁止**：
- ❌ 自实现 `Cipher.getInstance("AES/GCM/NoPadding")`
- ❌ 引入 `spring-security-crypto`、`bouncycastle`、`hutool-crypto`
- ❌ 硬编码密钥到代码 / yaml 明文

### 5.2 S2S 鉴权（独立服务模式）

> ⚠️ **本节原自研的 `S2SAuthInterceptor` 已废弃**。S2S Token 签发与校验统一由 `framework4j-accesstoken` 提供（`com.github.funcommons.framework4j:framework4j-accesstoken:v1.0.0`，JitPack）。

**Token 签发**（由外部认证服务调用，本服务只消费）：

```java
@Autowired
private AccessTokenGenerator generator;

// 在认证服务中：JWT + Redis 双验，含服务名 + 短过期
String token = generator.generateToken("S2S", Map.of(
    "service_name", "order-service",
    "expire_seconds", 3600
));
```

**Token 校验**（本服务接口加 `@RequiresToken` 注解，**禁止自研拦截器**）：

```java
@RestController
@RequestMapping("/v1/users")
public class UserController {

    @RequiresToken("S2S")   // ← 由 framework4j-accesstoken 自动解析 + 校验
    @GetMapping("/{id}")
    public ApiResponse<UserVO> getUser(@PathVariable String id) {
        return ApiResponse.success(userService.getById(id));
    }
}
```

**续期与踢人**（仅在认证服务使用）：

```java
// 续期（响应头自动返回 X-Token-Expire-At）
TokenPair pair = refreshTokenService.refreshAccessToken(refreshToken);

// 强制下线某用户所有设备
int revoked = generator.revokeByUser("S2S", "user-123");
```

**关键约束**：
- **服务间调用方**：`order-service` / `auth-service` / `permission-service` / `ops-console`（来自接口设计 §1.5）
- **不面向终端用户 / 第三方**：本服务无 B2C 登录入口
- **敏感接口**（解冻、平台配置等 Admin 操作）需 `framework4j-signature` 二次校验（本项目暂不启用，详见接口设计 §1.2）

---

## 六、性能与可扩展性

### 6.1 缓存策略

> 由 **`framework4j-cache`**（`com.github.funcommons.framework4j:framework4j-cache:v1.0.0`，JitPack）配置驱动；本服务通过 `@CacheableGet` / `@CacheableEvict` 注解或 `CacheService.get()` / `put()` 编程式 API 使用。**禁止自研 `CacheService` 实现**。

**多级缓存架构**（由 framework4j-cache 默认装配）：
```
┌─────────────────────────────────────────┐
│  L1: Caffeine（本地，进程内）             │
│      - TTL 5 分钟                       │
│      - 最大 10000 条                    │
│      - 用于热点数据                      │
│      - 框架配置：framework4j.cache.caffeine.* │
└─────────────────┬───────────────────────┘
                  │ miss
                  ▼
┌─────────────────────────────────────────┐
│  L2: Redis（分布式，跨进程）             │
│      - TTL 30 分钟                      │
│      - 用于全量数据                      │
│      - Lua 单飞防击穿                    │
│      - 框架配置：framework4j.cache.redis.* │
└─────────────────┬───────────────────────┘
                  │ miss
                  ▼
┌─────────────────────────────────────────┐
│  DB: PostgreSQL（持久化）                │
└─────────────────────────────────────────┘
```

**缓存 key 设计**（业务前缀由 framework4j 自动加 `iam4j:cache:`）：
```
user:{id}                     # 用户基础信息
user:accounts:{userId}        # 用户的账户列表
user:real_name:{userId}       # 实名信息
account:{id}                  # 账户基础信息
account:roles:{accountId}     # 账户角色列表
membership:{accountId}:{userId}  # 成员关系
```

**使用示例**：

```java
@CacheableGet(prefix = "user", key = "#id", ttlSeconds = 1800)
public User getById(Long id) { ... }

@CacheableEvict(prefix = "user", key = "#id")
public void delete(Long id) { ... }

// 编程式
User u = cacheService.get("user", id, 1800, () -> userMapper.selectById(id), User.class);
```

**不进缓存的对象**（合规要求）：
- `iami_user_phone.phone_encrypted`（密文）
- `iami_user_real_name.id_no_encrypted`（密文）
- `iami_account_real_name.credit_no_encrypted`（密文）
- `iami_platform.platform_ext`（含 OAuth 密钥）

**失效策略**：
- **Cache-Aside**（框架默认）：读 miss 时回源 DB
- **@CacheableEvict**：写操作显式失效
- **TTL 保底**：避免永久不一致
- **跨实例失效**：通过 MQ 广播失效（业务侧按需启用）

### 6.2 数据库优化

> 数据库方言：**PostgreSQL 16+**（详见 §2.2）。所有 SQL 示例按 PostgreSQL 重写。

**索引设计**（对应 `iam4j-identity数据库设计.md` 实际表名 `iami_*`）：
```sql
-- 用户表：覆盖常见 status + is_deleted 组合过滤
CREATE INDEX idx_user_status ON iami_user (status, is_deleted);
CREATE INDEX idx_user_created ON iami_user (created_at);

-- 手机表：phone_hash 上 SHA-256 哈希用于精确查找；部分唯一索引实现"一人主手机唯一"
CREATE INDEX idx_phone_hash ON iami_user_phone (phone_hash);
CREATE INDEX idx_phone_user ON iami_user_phone (user_id, is_deleted);
CREATE UNIQUE INDEX uk_phone_primary
    ON iami_user_phone (user_id)
    WHERE is_primary = TRUE AND is_deleted = FALSE;

-- 账户表
CREATE INDEX idx_account_type_status ON iami_account (type, status, is_deleted);
CREATE INDEX idx_account_name ON iami_account (name, is_deleted);

-- 成员关系：同一用户同一账户同一角色只能有一个 active（部分唯一索引）
CREATE INDEX idx_membership_user ON iami_membership (user_id, status, is_deleted);
CREATE INDEX idx_membership_account ON iami_membership (account_id, status, is_deleted);
CREATE UNIQUE INDEX uk_membership_active
    ON iami_membership (account_id, user_id, role_id)
    WHERE status = 'ACTIVE' AND is_deleted = FALSE;

-- JSONB 字段：GIN 索引支撑 tags / extra / platform_ext 查询
CREATE INDEX idx_user_attributes ON iami_user USING GIN (attributes);
CREATE INDEX idx_platform_ext ON iami_platform USING GIN (platform_ext);
```

**慢查询定位**：
- `EXPLAIN ANALYZE SELECT ...`（**非** `EXPLAIN`，PG 用 `ANALYZE` 实际执行）
- `pg_stat_statements` 视图查热点 SQL
- `framework4j-sql-tracing` 自动在 SQL 注释注入 `/* trace_id=xxx */`，便于 grep 业务调用栈

**分表策略**（未来）：
- 当 `iami_user` 表 > 5000 万行时，按 `user_id % 64` 分表（PostgreSQL `pg_partman` 或应用层路由）
- 当 `iami_account_change_log` 表 > 1 亿行时，按 `created_at` 月份分区（PG 原生 partitioning）
- 当 `iami_membership` 表 > 5 亿行时，按 `account_id % 32` 分表

**分表策略**（未来）：
- 当 `user` 表 > 5000 万行时，按 `user_id % 64` 分表
- 当 `membership_audit` 表 > 1 亿行时，按 `created_at` 月份分区

### 6.3 异步化

**领域事件发布（MQ 异步）**：
```java
@Service
public class UserServiceImpl {
    
    @Autowired
    private EventPublisher eventPublisher;
    
    public User createUser(CreateUserRequest req) {
        // ... 业务逻辑
        
        // 同步：写库
        userRepository.insert(user);
        
        // 异步：发事件（缓存失效、审计、跨服务通知）
        eventPublisher.publishAsync(new UserCreatedEvent(user.getId()));
        
        return user;
    }
}
```

---

## 七、测试策略

### 7.1 测试分层

```
┌─────────────────────────────────┐
│  单元测试（70%）                 │
│  - Service 业务逻辑              │
│  - 工具类（加密、ID 生成）        │
│  - 状态机                        │
└─────────────────────────────────┘
        │
┌─────────────────────────────────┐
│  集成测试（20%）                 │
│  - Repository（Testcontainers）  │
│  - Service + Mapper + DB         │
│  - 事务回滚测试                  │
└─────────────────────────────────┘
        │
┌─────────────────────────────────┐
│  端到端测试（10%）               │
│  - 双模式切换测试                │
│  - HTTP 接口测试（service 模式）  │
│  - Starter 装配测试（embedded）   │
└─────────────────────────────────┘
```

### 7.2 关键测试用例

**双模式切换测试**：
```java
@SpringBootTest
class DualModeTest {
    
    @Test
    void embeddedMode_shouldInjectServiceDirectly() {
        // given: embedded 模式
        // when: @Autowired UserService
        // then: 是本地实现，不是 Feign 代理
    }
    
    @Test
    void serviceMode_shouldExposeHttpApi() {
        // given: service 模式
        // when: GET /api/v1/users/1
        // then: 返回 JSON，状态码 200
    }
}
```

**领域逻辑测试**：
```java
@Test
void createUser_shouldCreatePersonalAccountAndMembership() {
    // given
    CreateUserRequest req = new CreateUserRequest("张三", "13812345678", null);
    
    // when
    User user = userService.createUser(req);
    
    // then
    assertNotNull(user.getId());
    assertNotNull(user.getDefaultAccountId());
    
    // 验证个人号已创建
    Account account = accountService.getById(user.getDefaultAccountId());
    assertEquals(AccountType.PERSONAL, account.getType());
    
    // 验证成员关系已创建
    List<Membership> memberships = membershipService.getUserMemberships(user.getId());
    assertEquals(1, memberships.size());
    assertEquals(OWNER_ROLE_ID, memberships.get(0).getRoleId());
}
```

---

## 八、部署与运维

### 8.1 构建产物

**Starter 模式构建**：
```bash
mvn clean install -DskipTests
# 产物：
# iam4j-identity-core-1.0.0.jar
# iam4j-identity-api-1.0.0.jar
# iam4j-spring-boot-starter-1.0.0.jar
# 发布到 Maven 私服，业务方引入
```

**独立服务构建**：
```bash
mvn clean package -pl iam4j-app -am
# 产物：
# iam4j-app-1.0.0.jar（Fat JAR，包含所有依赖）
# 部署为微服务
```

### 8.2 Docker 镜像

**Dockerfile**：
```dockerfile
FROM eclipse-temurin:17-jre-alpine

LABEL maintainer="iam4j-team"
LABEL version="1.0.0"

WORKDIR /app

COPY target/iam4j-app-1.0.0.jar app.jar

# JVM 调优参数
ENV JAVA_OPTS="-Xms512m -Xmx1024m -XX:+UseG1GC -XX:MaxGCPauseMillis=200"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
```

### 8.3 Kubernetes 部署

```yaml
# k8s/iam4j-identity.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: iam4j-identity
  namespace: iam
spec:
  replicas: 3
  selector:
    matchLabels:
      app: iam4j-identity
  template:
    metadata:
      labels:
        app: iam4j-identity
    spec:
      containers:
      - name: iam4j-identity
        image: registry.xxx.com/iam4j/iam4j-identity:1.0.0
        ports:
        - containerPort: 8080
        env:
        - name: SPRING_PROFILES_ACTIVE
          value: prod
        - name: IAM4J_DB_URL
          valueFrom:
            secretKeyRef:
              name: iam4j-secrets
              key: db-url
        - name: IAM4J_DB_PASSWORD
          valueFrom:
            secretKeyRef:
              name: iam4j-secrets
              key: db-password
        resources:
          requests:
            memory: "512Mi"
            cpu: "500m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
        livenessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 60
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
```

### 8.4 监控指标

**关键 Metrics**：
```java
// Counter：调用次数
Counter.builder("iam4j.user.create.count")
    .description("用户创建次数")
    .register(meterRegistry);

// Timer：调用耗时
Timer.builder("iam4j.user.create.duration")
    .description("用户创建耗时")
    .publishPercentiles(0.5, 0.95, 0.99)
    .register(meterRegistry);

// Gauge：当前活跃用户数
Gauge.builder("iam4j.user.active.count", userRepository::countActive)
    .description("活跃用户数")
    .register(meterRegistry);
```

**告警规则**：
- `iami_user_create_duration_p99 > 500ms` → 性能告警
- `iami_user_create_error_rate > 5%` → 错误率告警
- `iami_audit_log_write_count` 突增 10x → 安全告警

---

## 九、版本演进路径

### 9.1 v1.0（当前）

```
iam4j
├── iam4j-common
├── iam4j-identity          ← User/Account/Membership
├── iam4j-spring-boot-starter
├── iam4j-web
└── iam4j-app
```

**核心能力**：用户/账户/成员关系基础 CRUD

### 9.2 v1.1（短期）

```
iam4j
├── iam4j-common
├── iam4j-identity
├── iam4j-realname          ← 新增：实名（含企业实名变更）
├── iam4j-thirdparty        ← 新增：三方平台绑定
├── iam4j-spring-boot-starter
├── iam4j-web
└── iam4j-app
```

**新增**：实名（含企业实名变更）、三方平台绑定

### 9.3 v2.0（中期）

```
iam4j
├── iam4j-common
├── iam4j-identity
│   ├── iam4j-identity-user
│   ├── iam4j-identity-account
│   └── iam4j-identity-membership
├── iam4j-realname
├── iam4j-thirdparty
├── iam4j-starter
├── iam4j-web
└── iam4j-app
```

**演进**：identity 域细分为 3 个独立模块

### 9.4 v3.0（长期）

```
iam4j
├── iam4j-common
├── iam4j-identity
├── iam4j-realname
├── iam4j-thirdparty
├── iam4j-auth              ← 新增：认证
├── iam4j-authz             ← 新增：授权
├── iam4j-audit             ← 新增：审计
├── iam4j-starter
├── iam4j-web
└── iam4j-app
```

**完整 IAM 套件**：包含认证、授权、审计

---

## 十、命名约定总结

| 维度 | 名称 | 说明 |
|------|------|------|
| **项目根** | `iam4j` | 套件名 |
| **核心模块** | `iam4j-identity` | 身份数据（User/Account/Membership） |
| **Maven groupId** | `com.fun.commons.iam4j` | 统一 |
| **基础包路径** | `com.fun.commons.iam4j` | 统一 |
| **子模块包路径** | `com.fun.commons.iam4j.identity.model` | 命名规范 |
| **API 前缀** | `/api/v1` | 统一 |
| **日志标识** | `[IAM4J]` | 统一 |
| **Metrics 前缀** | `iami_` | 统一 |
| **配置前缀** | `iam4j` | 统一 |
| **数据库 schema** | `iam4j` | 统一 |
| **中文名** | 用户系统服务 | 对外沟通用 |

---

## 十一、关键设计决策总结

| 决策 | 选择 | 理由 |
|------|------|------|
| **JDK** | 17 LTS | 长期支持、现代特性 |
| **框架** | Spring Boot 3.2 | 生态最广、条件装配原生 |
| **ORM** | MyBatis-Plus | 国内主流、复杂 SQL 灵活 |
| **数据库** | **PostgreSQL 16+** | JSONB / GIN 索引 / 部分唯一索引 / 与设计文档 SQL 严格对齐 |
| **缓存** | Redis + Caffeine 多级（**由 framework4j-cache 提供**） | 性能 + 一致性平衡，**禁自研** |
| **MQ** | RocketMQ | 阿里系生态、事务消息 |
| **构建** | Maven 多模块 | 与 Spring 生态最匹配 |
| **双模式** | 条件装配 + Feign 代理 | 业务方代码零修改 |
| **加密** | **AES-256-GCM + SHA-256（由 framework4j-sensitive 提供）** | 性能 + 合规，**禁自研 Cipher** |
| **框架基建** | **framework4j v1.0.0（JitPack）** | **全量替换**自研加密 / 缓存 / 审计 / ID / S2S / 限流 / 幂等 / SQL 追踪 / 时间 / 多 DataSource |
| **Druid** | **`druid-spring-boot-3-starter`（Spring Boot 3.x 专用）** | **非** `druid-spring-boot-starter`（2.x） |
| **部署** | Docker + Kubernetes | 现代化部署 |
| **命名** | `iam4j-identity` | 概念精准、国际通用 |

---

**文档结束。本方案给出 `iam4j-identity` 从代码组织、双模式实现、技术栈、测试到部署运维的完整技术方案，业务方可按此实施。**
