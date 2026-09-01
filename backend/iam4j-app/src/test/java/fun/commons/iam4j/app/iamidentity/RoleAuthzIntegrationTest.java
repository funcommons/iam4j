package fun.commons.iam4j.app.iamidentity;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.framework4j.accesstoken.core.AccessTokenGenerator;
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
 * framework4j v1.4.1 角色鉴权端到端 — fail-closed 语义验证。
 *
 * <ul>
 *   <li>无 roles claim 的 token 调管理端点 → 403 / 10300（fail-closed）</li>
 *   <li>PLATFORM_ADMIN 角色 token → 通过角色校验（业务层正常响应）</li>
 *   <li>普通端点（GET /v1/users/{id}）不受 roles 声明影响 → 维持 401/200 语义</li>
 * </ul>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("service")
@TestPropertySource(properties = "iam4j.security.allow-default-secrets=true")
@DisplayName("v1.4.1 @RequiresToken 角色鉴权 — 管理端点 fail-closed")
class RoleAuthzIntegrationTest {

    @LocalServerPort int port;
    @Autowired TestRestTemplate http;
    @Autowired AccessTokenGenerator tokenGenerator;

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

    private HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        h.add("Authorization", "Bearer " + token);
        return h;
    }

    private ResponseEntity<String> createPlatform(String token) {
        Map<String, Object> body = Map.of(
                "platform_type", "roleauth" + System.nanoTime() % 100000L,
                "platform_name", "角色鉴权测试");
        return http.exchange(base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(body, bearer(token)), String.class);
    }

    @Test
    @DisplayName("1) 无 roles claim 的 token 调管理端点 → 403 + 10300（fail-closed）")
    void token_without_roles_gets_403() throws Exception {
        String token = tokenGenerator.generateToken("WEB", Map.of("uid", "700001", "jti", java.util.UUID.randomUUID().toString()));
        ResponseEntity<String> resp = createPlatform(token);

        assertThat(resp.getStatusCode().value()).as("body=%s", resp.getBody()).isEqualTo(403);
        ApiResponse<?> parsed = M.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10300);
    }

    @Test
    @DisplayName("2) PLATFORM_ADMIN 角色 token → 角色校验通过（业务响应）")
    void token_with_platform_admin_passes_role_check() throws Exception {
        String token = tokenGenerator.generateToken("WEB", Map.of(
                "jti", java.util.UUID.randomUUID().toString(),
                "uid", "700002",
                "roles", List.of("PLATFORM_ADMIN")));
        ResponseEntity<String> resp = createPlatform(token);

        // 角色校验通过 → 进入业务层（200 + 业务 code，不再 403/10300）
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).doesNotContain("10300");
    }

    @Test
    @DisplayName("3) 普通端点不声明 roles → 无 roles 的 token 行为不变")
    void open_endpoint_unaffected_by_roles_claim() {
        String token = tokenGenerator.generateToken("WEB", Map.of("uid", "700003", "jti", java.util.UUID.randomUUID().toString()));
        ResponseEntity<String> resp = http.exchange(base + "/v1/users/700003", HttpMethod.GET,
                new HttpEntity<>(null, bearer(token)), String.class);

        // token 校验通过 → 业务 code=10400（用户不存在），HTTP 200
        assertThat(resp.getStatusCode().value()).isEqualTo(200);
        assertThat(resp.getBody()).contains("\"code\":10400");
    }
}
