package fun.commons.iam4j.app.iamidentity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * IamPlatformController 7 endpoint 集成测试 — 端到端跑通 HTTP → Service → DB → HTTP。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "framework4j.access-token.enabled=false,framework4j.access-token.path-patterns=",})
@ActiveProfiles("service")
@DisplayName("IamPlatformController — 7 API 集成测试")
class IamPlatformControllerIntegrationTest {

    @DynamicPropertySource
    static void registerDs(DynamicPropertyRegistry r) {
        String url = System.getenv().getOrDefault("IAM4J_TEST_DB_URL",
                "jdbc:postgresql://localhost:5432/postgres?currentSchema=iam4j_test");
        r.add("spring.datasource.url", () -> url);
        r.add("spring.datasource.username", () -> System.getenv().getOrDefault("DB_USER", "admin"));
        r.add("spring.datasource.password", () -> System.getenv().getOrDefault("DB_PASSWORD", "test@2026"));
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @LocalServerPort int port;
    @Autowired TestRestTemplate http;

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private static final ParameterizedTypeReference<ApiResponse<List<PlatformDto>>> LIST_DTO =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<PlatformDto>> ONE_DTO =
            new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<PlatformAdminDto>> ADMIN_DTO =
            new ParameterizedTypeReference<>() {};

    private String base;
    private String platType;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        base = "http://localhost:" + port;
        platType = "test_plat_" + System.currentTimeMillis() % 1000000L;
    }

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    // ============================================================
    // PLAT-001/002
    // ============================================================
    @Test
    @DisplayName("PLAT-001/002 创建后能 list + getByType 查到")
    void plat_001_002_listAndGet() throws Exception {
        // create first
        ResponseEntity<ApiResponse<PlatformAdminDto>> created = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "TestPlatform",
                        "https://icon", 3, 5,
                        Map.of("clientId", "abc123"), "remark"), json()),
                ADMIN_DTO);
        assertThat(created.getBody().getCode()).isEqualTo(0);
        assertThat(created.getBody().getData().hasPlatformExt()).isTrue();
        assertThat(created.getBody().getData().platformExtSize()).isGreaterThan(0);

        // list active — 至少含新建
        ResponseEntity<ApiResponse<List<PlatformDto>>> list = http.exchange(
                base + "/v1/third-party-platforms", HttpMethod.GET, null, LIST_DTO);
        assertThat(list.getBody().getCode()).isEqualTo(0);
        assertThat(list.getBody().getData()).extracting(PlatformDto::platformType)
                .contains(platType);

        // getByType
        ResponseEntity<ApiResponse<PlatformDto>> one = http.exchange(
                base + "/v1/third-party-platforms/" + platType, HttpMethod.GET, null, ONE_DTO);
        assertThat(one.getBody().getCode()).isEqualTo(0);
        assertThat(one.getBody().getData().platformName()).isEqualTo("TestPlatform");
    }

    // ============================================================
    // PLAT-003 admin list + 10401 dup
    // ============================================================
    @Test
    @DisplayName("PLAT-003 adminList + PLAT-004 duplicateType 10401")
    void plat_003_004_dup() throws Exception {
        // create
        http.exchange(base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "P", null, 1, 0, null, null), json()),
                ADMIN_DTO);

        // dup create
        ResponseEntity<String> dup = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "Dup", null, 1, 0, null, null), json()),
                String.class);
        assertThat(dup.getStatusCode()).isEqualTo(HttpStatus.OK);
        ApiResponse<?> parsed = MAPPER.readValue(dup.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10401);

        // admin list
        ResponseEntity<String> adminList = http.exchange(
                base + "/v1/admin/third-party-platforms?keyword=" + platType + "&page=1&size=10",
                HttpMethod.GET, null, String.class);
        ApiResponse<?> listResp = MAPPER.readValue(adminList.getBody(), ApiResponse.class);
        assertThat(listResp.getCode()).isEqualTo(0);
        // verify our platform is in the list (data shape is IPage JSON)
        String dataJson = MAPPER.writeValueAsString(listResp.getData());
        assertThat(dataJson).contains(platType);
    }

    // ============================================================
    // PLAT-005 update + 10400 unknown
    // ============================================================
    @Test
    @DisplayName("PLAT-005 update 正常 + 不存在 id 10400")
    void plat_005_updateAndNotFound() throws Exception {
        // create
        ResponseEntity<ApiResponse<PlatformAdminDto>> created = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "P", null, 1, 0,
                        Map.of("k", "v"), "r"), json()),
                ADMIN_DTO);
        String platformId = created.getBody().getData().platformId();

        // update name
        ResponseEntity<ApiResponse<PlatformAdminDto>> upd = http.exchange(
                base + "/v1/admin/third-party-platforms/" + platformId, HttpMethod.PATCH,
                new HttpEntity<>(new UpdatePlatformRequest("改名", null, null, null, null, "新备注"), json()),
                ADMIN_DTO);
        assertThat(upd.getBody().getCode()).isEqualTo(0);
        assertThat(upd.getBody().getData().platformName()).isEqualTo("改名");
        assertThat(upd.getBody().getData().remark()).isEqualTo("新备注");

        // 10400 unknown id
        ResponseEntity<String> nf = http.exchange(
                base + "/v1/admin/third-party-platforms/9999999999", HttpMethod.PATCH,
                new HttpEntity<>(new UpdatePlatformRequest("x", null, null, null, null, null), json()),
                String.class);
        ApiResponse<?> nfResp = MAPPER.readValue(nf.getBody(), ApiResponse.class);
        assertThat(nfResp.getCode()).isEqualTo(10400);
    }

    // ============================================================
    // PLAT-006 status toggle + 10402 already
    // ============================================================
    @Test
    @DisplayName("PLAT-006 上下架切换 + 已上架再上架 10402")
    void plat_006_statusToggle() throws Exception {
        // create (默认 is_active=true)
        ResponseEntity<ApiResponse<PlatformAdminDto>> created = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "P", null, 1, 0, null, null), json()),
                ADMIN_DTO);
        String id = created.getBody().getData().platformId();

        // already active → 10402
        ResponseEntity<String> again = http.exchange(
                base + "/v1/admin/third-party-platforms/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangePlatformStatusRequest("ACTIVATE", null), json()),
                String.class);
        ApiResponse<?> againResp = MAPPER.readValue(again.getBody(), ApiResponse.class);
        assertThat(againResp.getCode()).isEqualTo(10402);

        // deactivate
        ResponseEntity<ApiResponse<PlatformAdminDto>> off = http.exchange(
                base + "/v1/admin/third-party-platforms/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangePlatformStatusRequest("DEACTIVATE", "test"), json()),
                ADMIN_DTO);
        assertThat(off.getBody().getCode()).isEqualTo(0);
        assertThat(off.getBody().getData().isActive()).isFalse();

        // activate again
        ResponseEntity<ApiResponse<PlatformAdminDto>> on = http.exchange(
                base + "/v1/admin/third-party-platforms/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangePlatformStatusRequest("ACTIVATE", null), json()),
                ADMIN_DTO);
        assertThat(on.getBody().getCode()).isEqualTo(0);
        assertThat(on.getBody().getData().isActive()).isTrue();
    }

    // ============================================================
    // PLAT-007 audit logs ≥3 entries
    // ============================================================
    @Test
    @DisplayName("PLAT-007 审计日志：CREATE + UPDATE + ACTIVATE/DEACTIVATE 都有记录")
    void plat_007_auditLogs() throws Exception {
        // create
        ResponseEntity<ApiResponse<PlatformAdminDto>> created = http.exchange(
                base + "/v1/admin/third-party-platforms", HttpMethod.POST,
                new HttpEntity<>(new CreatePlatformRequest(platType, "P", null, 1, 0,
                        Map.of("k", "v"), "r"), json()),
                ADMIN_DTO);
        String id = created.getBody().getData().platformId();

        // update
        http.exchange(base + "/v1/admin/third-party-platforms/" + id, HttpMethod.PATCH,
                new HttpEntity<>(new UpdatePlatformRequest("改名", null, null, null, null, null), json()),
                ADMIN_DTO);

        // deactivate + activate
        http.exchange(base + "/v1/admin/third-party-platforms/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangePlatformStatusRequest("DEACTIVATE", null), json()),
                ADMIN_DTO);
        http.exchange(base + "/v1/admin/third-party-platforms/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangePlatformStatusRequest("ACTIVATE", null), json()),
                ADMIN_DTO);

        // query audit logs
        ResponseEntity<String> logs = http.exchange(
                base + "/v1/admin/third-party-platforms/audit-logs?platformId=" + id + "&page=1&size=20",
                HttpMethod.GET, null, String.class);
        ApiResponse<?> logsResp = MAPPER.readValue(logs.getBody(), ApiResponse.class);
        assertThat(logsResp.getCode()).isEqualTo(0);

        String dataJson = MAPPER.writeValueAsString(logsResp.getData());
        // 4 actions expected: CREATE, UPDATE, DEACTIVATE, ACTIVATE
        assertThat(dataJson).contains("CREATE");
        assertThat(dataJson).contains("UPDATE");
        assertThat(dataJson).contains("DEACTIVATE");
        assertThat(dataJson).contains("ACTIVATE");
        // before/after 是快照 JSON
        assertThat(dataJson).contains("platform_name");
    }

    // ============================================================
    // PLAT-002 not found
    // ============================================================
    @Test
    @DisplayName("PLAT-002 getByType 未知 platformType → 10400")
    void plat_002_notFound() throws Exception {
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/third-party-platforms/never_exists_xxx", HttpMethod.GET, null, String.class);
        ApiResponse<?> parsed = MAPPER.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10400);
    }
}
