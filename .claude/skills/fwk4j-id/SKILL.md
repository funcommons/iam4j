---
name: fwk4j-id
description: framework4j 分布式 ID（Snowflake 雪花 + OpenID 12 字符混淆 + 校验位 + Redis/IP WorkerIdStrategy + MyBatis Plus 集成 + TypeHandler + Jackson Serializer）。触发词：Snowflake、OpenID、分布式 ID、IdObfuscator、雪花算法、WorkerIdStrategy、toOpenId、fromOpenId、IdObfuscator、worker-id、12 字符。
version: 1.0.0
enabled: true
metadata:
  type: module-spec
  category: backend-data
  tags: [snowflake, open-id, distributed-id]
  language: zh-CN
  artifactId: framework4j-id
  config-prefix: framework4j.id
  examples:
    - "生成分布式 ID"                 # → snowflake.nextId()
    - "ID 混淆防爬"                   # → IdObfuscator.toOpenId
    - "OpenID 还原"                   # → IdObfuscator.fromOpenId
    - "ID 序列号防 JS 精度丢失"        # → Long→String + OpenID
---

# framework4j-id 分布式 ID

## Snowflake

```java
@Autowired private SnowflakeDistributor snowflake;

long id = snowflake.nextId();  // → 892310293123123（全局唯一 + 单调递增）
```

## OpenID 混淆（12 字符 + 校验位）

```java
long original = 123456789L;
String openId = IdObfuscator.toOpenId(original);         // → "DxjWpoSI9f6Q"
long restored = IdObfuscator.fromOpenId(openId);         // → 123456789
String prefixed = IdObfuscator.toOpenId(original, "ORD"); // → "ORD_DxjWpoSI9f6Q"
```

- 连续 ID → 离散 OpenID（防爬/防暴露业务量）
- 12 字符（11 数据 + 1 校验位）
- 固化字符集（防 JDK 版本差异）
- MyBatis TypeHandler + Jackson Serializer 全链路适配

## OpenID JSON 序列化（v1.3+ 重构）

v1.3.x 起 OpenID 的 Jackson 适配重构为 `OpenIdTypeSupport`，配置前缀 `framework4j.openid`（默认 `matchIfMissing=true`，即默认启用）：

```yaml
framework4j:
  openid:
    enabled: true                   # 默认 true
    support-integer: true           # Long/long 字段序列化为 OpenID 字符串
    support-string: true            # String 字段（值为 OpenID）自动反序列化还原
    accept-numeric-fallback: true   # 入参仍接受原始数字（兼容旧客户端）
```

- 新增 `OpenIdLongCodec`、集合/标量专用 Serializer/Deserializer（`OpenIdCollectionJsonSerializer`、`OpenIdScalarDeserializer` 等），集合字段（`List<Long>` 等）也能全链路转换
- 旧 `OpenIdTypeUtils` 已移除，改为 `OpenIdTypeSupport`（`builder().integer(true).string(true).fallback(true).build()`）
- `accept-numeric-fallback=false` 可强制入参只收 OpenID 字符串（更严格）

## WorkerIdStrategy

| 策略 | 说明 |
|---|---|
| `redis`（默认） | Redis 租约（0-1023 slot，心跳 CAS 续期） |
| `ip-hash` | IP 哈希（无 Redis 场景） |

## 配置

```yaml
framework4j:
  id:
    enabled: true
    worker-id-strategy: redis  # 或 ip-hash
    mybatis:
      enabled: true            # 自动注册 MyBatis Plus IdentifierGenerator
```

## 引入

```xml
<dependency>
    <groupId>com.github.funcommons.framework4j</groupId>
    <artifactId>framework4j-id</artifactId>
    <version>v1.4.1</version>
</dependency>
```
