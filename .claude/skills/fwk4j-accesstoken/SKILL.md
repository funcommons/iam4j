---
name: fwk4j-accesstoken
description: framework4j AccessToken 鉴权（JWT + Redis 双验 + Refresh 家族轮转 + 重用检测 + maxRotations + 踢人 + X-Token-Expire-At + v1.4.1 角色鉴权 roles/anyRole）。触发词：AccessToken、@RequiresToken、RefreshToken、TokenPair、JWT、登录、refresh、jti、family、revokeByUser、踢人、强退、X-Token-Expire-At、Token 过期、续期、角色鉴权、roles、anyRole、PLATFORM_ADMIN、403、10300、updateClaims。
version: 1.0.0
enabled: true
metadata:
  type: module-spec
  category: backend-security
  tags: [jwt, token, refresh, auth, redis]
  language: zh-CN
  artifactId: framework4j-accesstoken
  config-prefix: framework4j.access-token
  examples:
    - "用户登录怎么发 Token"          # → generator.generateToken / generateTokenPair
    - "接口加登录校验"                # → @RequiresToken("WEB")
    - "refresh token 怎么轮转"        # → refreshTokenService.refreshAccessToken
    - "管理员踢用户下线"              # → generator.revokeByUser
    - "Token 快过期了前端怎么知道"     # → X-Token-Expire-At 响应头
    - "管理接口只让管理员调"          # → @RequiresToken(value="WEB", anyRole={...})（v1.4.1）
    - "角色变了要重新登录吗"           # → updateClaims 实时生效，无需重登（v1.4.1）
---

# framework4j-accesstoken 鉴权

## 生成 Token

```java
@Autowired private AccessTokenGenerator generator;
@Autowired private RefreshTokenService refreshTokenService;

// 仅 access token
String token = generator.generateToken("WEB", Map.of("uid", "u-123"));

// access + refresh pair
TokenPair pair = refreshTokenService.generateTokenPair(Map.of("uid", "u-123"));
// pair.accessToken() / pair.refreshToken() / pair.familyId()
```

## 保护接口

```java
@RequiresToken("WEB")  // 校验 access token（type 默认 access）
@GetMapping("/v1/users/{id}")
public ApiResponse<User> getUser(@PathVariable String id) { ... }

@RequiresToken(value = "WEB", type = "refresh")  // refresh 端点
@PostMapping("/v1/auth/refresh")
public ApiResponse<?> refresh(@RequestBody RefreshRequest req) { ... }
```

## Refresh 轮转

```java
TokenPair rotated = refreshTokenService.refreshAccessToken(refreshToken);
// 一次性：旧 jti 标记 consumed，新 jti 写入 family hash
// 重用检测：旧 refresh 被复用 → 撤销整族 + 毒丸
```

## 踢人（强退）

```java
int revoked = generator.revokeByUser("WEB", "user-123");
// 删除该用户所有 session + jti 加入撤销 Set
```

## 角色鉴权（v1.4.1+）

登录时在 claims 里携带角色（key 约定 `roles`）：

```java
claims.put("roles", List.of("PLATFORM_ADMIN", "ACCOUNT_ADMIN"));
generator.generateToken("WEB", claims);
```

声明式校验：`roles` = 全匹配（AND），`anyRole` = 任一匹配（OR），同时声明须都满足：

```java
@RequiresToken(value = "WEB", roles = {"PLATFORM_ADMIN"})
@RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "ACCOUNT_ADMIN"})
```

- **fail-closed**：声明了角色要求但令牌无 `roles` claim → 403 / 10300。给存量端点新加 roles 后老 token（签发时无 roles）会 403，需重登或 `updateClaims` 补发
- 两者都空（默认）不做角色校验 —— 纯 `@RequiresToken("WEB")` 行为不变，零迁移成本
- `type = "refresh"` 端点不做角色校验
- **角色变更实时生效**：`generator.updateClaims("WEB", uid, newClaims)` — 校验链路每次请求从用户级 Redis metadata 读 claims，更新后下一请求即生效（TTL 保留），无需重签/重登；强制下线仍用 `revokeByUser`

## X-Token-Expire-At 响应头

每次 access token 校验通过，响应头自动返回剩余秒数：
```
X-Token-Expire-At: 5400
```
客户端 < 5min 时主动 refresh。

## 配置

```yaml
framework4j:
  access-token:
    enabled: true
    redis-name: default
    secret-key: ${JWT_SECRET}       # ≥ 32 字符
    hash-salt: ${HASH_SALT}
    policies:
      WEB:
        key: [uid]
        expire-time: 7200            # access TTL 2h
        max-usage: -1                # 无限次
        auto-renew: true
        renew-increment: 1800        # 续期 30min
```

### 关闭 / 测试环境注意

- 关闭整个模块用 `framework4j.access-token.enabled=false`（自动配置 `@ConditionalOnProperty` 整体不装配）
- **空 `path-patterns` 语义（v1.4.1 起）**：显式 `path-patterns: []` = 跳过拦截器注册、不拦截任何路径（启动 WARN）；不配置 = 默认拦截 `/**`。v1.4.0 及以前空列表会拦截 `/**`，是历史误配点
- 测试中跳过鉴权：`enabled=false` 或显式空列表均可

## 引入

```xml
<dependency>
    <groupId>com.github.funcommons.framework4j</groupId>
    <artifactId>framework4j-accesstoken</artifactId>
    <version>v1.4.1</version>
</dependency>
```
