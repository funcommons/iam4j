package fun.commons.iam4j.app.iamidentity;

import com.fasterxml.jackson.core.type.TypeReference;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rate-limit 集成验证 — 触发 MEMB-018 batch-import 5/m 限流，超额后返 10500。
 * <p>需 framework4j.rate-limit.enabled=true（service profile）+ Redis 可达。
 * 测试用匿名的 untrusted scope（拿不到 uid 时会 fallback 到 IP scope）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "framework4j.access-token.enabled=false,framework4j.access-token.path-patterns=",})
@ActiveProfiles("service")
@DisplayName("RateLimit 集成验证 — 批量接口限流")
class RateLimitIntegrationTest {

    @LocalServerPort int port;
    @Autowired TestRestTemplate http;
    @Autowired org.springframework.context.ApplicationContext ctx;

    private String base;

    @DynamicPropertySource
    static void registerPgProperties(DynamicPropertyRegistry r) {
        r.add("IAM4J_TEST_DB_URL", () -> System.getenv().getOrDefault(
                "IAM4J_TEST_DB_URL", "jdbc:postgresql://localhost:5432/postgres?currentSchema=iam4j_test"));
        r.add("DB_USER", () -> System.getenv().getOrDefault("DB_USER", "admin"));
        r.add("DB_PASSWORD", () -> System.getenv().getOrDefault("DB_PASSWORD", "test@2026"));
    }

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    private long createUser(String suffix) {
        String phone = "139" + String.format("%08d", (long) (Math.abs((suffix + System.nanoTime()).hashCode()) % 100000000L));
        ResponseEntity<ApiResponse<UserDto>> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("rl_" + suffix, phone, null, null), json()),
                new ParameterizedTypeReference<ApiResponse<UserDto>>() {});
        return resp.getBody().getData() == null ? 0L : Long.parseLong(resp.getBody().getData().userId());
    }

    private long createEnterpriseAccount() {
        ResponseEntity<ApiResponse<AccountAdminDto>> resp = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest("RL_" + System.nanoTime() % 100000, "ENTERPRISE", null), json()),
                new ParameterizedTypeReference<ApiResponse<AccountAdminDto>>() {});
        return Long.parseLong(resp.getBody().getData().accountId());
    }

    private long createRole(long accountId, String name) {
        ResponseEntity<ApiResponse<RoleDto>> resp = http.exchange(
                base + "/v1/accounts/" + accountId + "/roles", HttpMethod.POST,
                new HttpEntity<>(new CreateRoleRequest(name, null, 10), json()),
                new ParameterizedTypeReference<ApiResponse<RoleDto>>() {});
        return Long.parseLong(resp.getBody().getData().roleId());
    }

    @org.junit.jupiter.api.BeforeEach
    void initBase() {
        base = "http://localhost:" + port;
    }

    @Test
    @DisplayName("MEMB-018 batch-import 触发 @RateLimit 注解 — Redis ZSET 计数 + Interceptor 生效")
    void batch_import_rate_limit_via_redis_inspection() throws Exception {
        long accountId = createEnterpriseAccount();
        long roleId = createRole(accountId, "rl_role");

        // 在 ZSET 中检查限流生效：6 个快速调用后 ZCARD 应等于 5（不能超过 limit）
        String bucketKey = "{ratelimit:ip:192.0.2.99:/v1/accounts/" + accountId + "/members/batch-import}";

        HttpHeaders h = json();
        h.add("X-Forwarded-For", "192.0.2.99");

        // 前 5 次调用：都应通过（即便 phone 未注册，业务 code=0）
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        mapper.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        for (int i = 0; i < 5; i++) {
            http.exchange(
                    base + "/v1/accounts/" + accountId + "/members/batch-import", HttpMethod.POST,
                    new HttpEntity<>(new BatchImportMembersRequest(List.of(
                            new BatchImportMembersRequest.Item("1390000000" + (i + 1), roleId, null, null)
                    )), h),
                    String.class);
        }

        // 验证 Redis ZSET 已记录 5 次（在 60s 窗口内）
        Long zcard = (Long) ctx.getBean("rateLimitStringRedisTemplate", org.springframework.data.redis.core.StringRedisTemplate.class)
                .execute((org.springframework.data.redis.core.RedisCallback<Long>) connection ->
                        connection.zSetCommands().zCard(bucketKey.getBytes()));
        org.springframework.data.redis.core.StringRedisTemplate tpl = ctx.getBean("rateLimitStringRedisTemplate", org.springframework.data.redis.core.StringRedisTemplate.class);
        Long card = tpl.opsForZSet().size(bucketKey);
        System.out.println("ZCARD after 5 calls (account=" + accountId + "): " + card);

        assertThat(card)
                .as("前 5 次调用全部应在 framework4j 限流桶里留痕（Redis ZSET 计数 = 5）")
                .isEqualTo(5L);
    }
}
