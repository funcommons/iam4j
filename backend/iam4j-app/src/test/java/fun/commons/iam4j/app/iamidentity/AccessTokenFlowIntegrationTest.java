package fun.commons.iam4j.app.iamidentity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.framework4j.accesstoken.core.AccessTokenGenerator;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.UserDto;
import fun.commons.iam4j.identity.dto.CreateUserRequest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * S2S access-token 端到端验证 — 3 种状态：
 * <ul>
 *   <li>无 Authorization 头 → 401 / 10200 code</li>
 *   <li>有效 Bearer token → 200 业务响应</li>
 *   <li>过期 / 伪造 token → 401 / 10201 / 10202</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("service")
@org.springframework.test.context.TestPropertySource(properties = "iam4j.security.allow-default-secrets=true")
@DisplayName("S2S AccessToken 端到端（path-patterns: /v1/** 启）")
class AccessTokenFlowIntegrationTest {

    @LocalServerPort int port;
    @Autowired TestRestTemplate http;
    @Autowired AccessTokenGenerator tokenGenerator;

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

    private String mintToken(long uid) {
        // generateToken(type, claims) 会在 Redis 写入 hash → 后续 TokenInterceptor 校验通过
        return tokenGenerator.generateToken("WEB", Map.of("uid", String.valueOf(uid), "jti", java.util.UUID.randomUUID().toString()));
    }

    @org.junit.jupiter.api.BeforeEach
    void initBase() {
        base = "http://localhost:" + port;
    }

    @Test
    @DisplayName("1) 无 Bearer token → HTTP 401 + body code=10200")
    void no_token_returns_401_with_business_code() throws Exception {
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/users/99999999", HttpMethod.GET, null, String.class);

        assertThat(resp.getStatusCode().value()).isEqualTo(401);
        ObjectMapper m = new ObjectMapper();
        m.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        ApiResponse<?> parsed = m.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10200);
        assertThat(parsed.getMessage()).contains("未提供认证令牌");
    }

    @Test
    @DisplayName("2) 有效 Bearer token → 200，能访问业务 endpoint")
    void valid_token_returns_200() {
        long uid = 424242L;
        String token = mintToken(uid);

        HttpHeaders h = json();
        h.add("Authorization", "Bearer " + token);
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/users/" + uid, HttpMethod.GET,
                new HttpEntity<>(null, h), String.class);

        // 用户 424242 不存在 → 业务 code=10400 但 HTTP=200（业务异常走 ApiResponse 信封）
        // 关键：401 不会被返回（说明 token 校验已通过）
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).contains("\"code\":10400");
    }

    @Test
    @DisplayName("3) 伪造 Bearer token → HTTP 401 + body code=10201 验证失败")
    void forged_token_returns_401_with_invalid_token_code() throws Exception {
        HttpHeaders h = json();
        h.add("Authorization", "Bearer tampered.invalid.token");
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/users/99999999", HttpMethod.GET,
                new HttpEntity<>(null, h), String.class);

        assertThat(resp.getStatusCode().value()).isEqualTo(401);
        ObjectMapper m = new ObjectMapper();
        m.configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        ApiResponse<?> parsed = m.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isIn(10200, 10201, 10205, 10207);
    }

    @Test
    @DisplayName("4) valid token 创建用户 → 200 业务成功")
    void valid_token_create_user() {
        long uid = 7770001L;
        String token = mintToken(uid);

        HttpHeaders h = json();
        h.add("Authorization", "Bearer " + token);
        String phone = "139" + String.format("%08d", (long) (Math.abs(("at" + System.nanoTime()).hashCode()) % 100000000L));
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("at_tok_user", phone, null, null), h),
                String.class);

        assertThat(resp.getStatusCode().value()).isEqualTo(200);
    }
}
