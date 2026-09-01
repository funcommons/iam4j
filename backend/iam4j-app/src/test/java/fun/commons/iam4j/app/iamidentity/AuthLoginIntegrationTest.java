package fun.commons.iam4j.app.iamidentity;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.framework4j.web.ApiResponse;
import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * IamAuthController 登录端点端到端。
 *
 * <ul>
 *   <li>错误 operator-key → 10204</li>
 *   <li>正确 key → 带 roles claim（服务端固定角色集）的 token；用该 token 调管理端点可通过角色校验；
 *       响应含 operator_name</li>
 *   <li>旧版请求体自报 roles 字段被忽略 — 不会获得额外角色（P0 安全语义）</li>
 *   <li>登录端点在 access-token path-patterns 白名单内（无需 token 即可调）</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("service")
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "iam4j.auth.operator-key=test-operator-key-123"})
@DisplayName("控制台登录 /v1/auth/login — 端到端")
class AuthLoginIntegrationTest {

    @LocalServerPort int port;
    @Autowired TestRestTemplate http;

    private static final ObjectMapper M = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private String base;

    @DynamicPropertySource
    static void registerDs(DynamicPropertyRegistry r) {
        String url = System.getenv().getOrDefault("IAM4J_TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/postgres?currentSchema=iam4j_test");
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> System.getenv().getOrDefault("DB_USER", "admin"));
        r.add("spring.datasource.password", () -> System.getenv().getOrDefault("DB_PASSWORD", "test@2026"));
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @BeforeEach
    void setUp() {
        base = "http://localhost:" + port;
    }

    private ResponseEntity<String> login(String operatorKey, List<String> roles) {
        Map<String, Object> body = roles == null
                ? Map.of("operator_key", operatorKey)
                : Map.of("operator_key", operatorKey, "roles", roles);
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange(base + "/v1/auth/login", HttpMethod.POST,
                new HttpEntity<>(body, h), String.class);
    }

    @Test
    @DisplayName("1) 错误 operator-key → HTTP 200 信封 code=10204")
    void wrong_key_rejected() throws Exception {
        ResponseEntity<String> resp = login("wrong-key", null);
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        ApiResponse<?> parsed = M.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10204);
    }

    @Test
    @DisplayName("2) 正确 key → 服务端固定角色 + operator_name；token 可调管理端点")
    void valid_key_issues_usable_admin_token() throws Exception {
        ResponseEntity<String> resp = login("test-operator-key-123", List.of("PLATFORM_ADMIN"));
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        ApiResponse<?> parsed = M.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(0);

        var data = M.readTree(resp.getBody()).get("data");
        String token = data.at("/access_token").asText();
        assertThat(token).isNotBlank();
        // console-admin 播种为固定全量角色；operator_name 来自凭证表
        assertThat(data.at("/operator_name").asText()).isEqualTo("console-admin");
        List<String> roles = M.convertValue(data.get("roles"), List.class);
        assertThat(roles).contains("PLATFORM_ADMIN", "SUPER_ADMIN").doesNotContain("HACKER");

        // 用该 token 调 PLAT 管理列表（anyRole SUPER_ADMIN|PLATFORM_ADMIN）→ 不再 403
        HttpHeaders h = new HttpHeaders();
        h.add("Authorization", "Bearer " + token);
        ResponseEntity<String> adminResp = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.GET,
                new HttpEntity<>(null, h), String.class);
        assertThat(adminResp.getStatusCode().value()).isEqualTo(200);
        assertThat(adminResp.getBody()).doesNotContain("10300");
    }

    @Test
    @DisplayName("3) 旧客户端自报 roles=HACKER 被忽略 — 不授予未知角色")
    void client_declared_roles_ignored() throws Exception {
        ResponseEntity<String> resp = login("test-operator-key-123", List.of("HACKER"));
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        ApiResponse<?> parsed = M.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(0);

        List<String> roles = M.convertValue(M.readTree(resp.getBody()).at("/data/roles"), List.class);
        assertThat(roles).isNotEmpty().doesNotContain("HACKER");
    }

    @Test
    @DisplayName("4) 无 token 可直接访问登录端点（在 exclude 白名单）")
    void login_endpoint_is_public() {
        ResponseEntity<String> resp = login("any", null);
        // 10204 业务错误而非 401 → 说明请求穿过了 TokenInterceptor
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).contains("10204");
    }

    @Test
    @DisplayName("3b) refresh 轮换：refresh_token 换新 access+refresh 对")
    void refresh_rotates_token_pair() throws Exception {
        ResponseEntity<String> resp = login("test-operator-key-123", null);
        assertThat(M.readTree(resp.getBody()).at("/data/refresh_token").asText()).isNotBlank();

        String refreshToken = M.readTree(resp.getBody()).at("/data/refresh_token").asText();
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> r2 = http.exchange(base + "/v1/auth/refresh", HttpMethod.POST,
                new HttpEntity<>(Map.of("refresh_token", refreshToken), h), String.class);
        assertThat(r2.getStatusCode().value()).isEqualTo(200);
        assertThat(M.readTree(r2.getBody()).at("/data/access_token").asText()).isNotBlank();
        // 轮换：新 refresh 与旧不同
        assertThat(M.readTree(r2.getBody()).at("/data/refresh_token").asText()).isNotEqualTo(refreshToken);
    }

}
