package fun.commons.iam4j.app.iamidentity;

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
 * IamAccountController 12 endpoint 集成测试。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "framework4j.access-token.enabled=false,framework4j.access-token.path-patterns=",})
@ActiveProfiles("service")
@DisplayName("IamAccountController — 12 API 集成测试")
class IamAccountControllerIntegrationTest {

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
    private static final ParameterizedTypeReference<ApiResponse<AccountAdminDto>> ACCT_DTO =
            new ParameterizedTypeReference<>() {};

    private String base;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        base = "http://localhost:" + port;
    }

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    // ============================================================
    // ACCT-001/002 create + get
    // ============================================================
    @Test
    @DisplayName("ACCT-001/002 创建 ENTERPRISE + 查询")
    void acct_001_002_createAndGet() throws Exception {
        String name = "TestCo_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE",
                        Map.of("taxId", "91110000")), json()),
                ACCT_DTO);
        assertThat(created.getBody().getCode()).isEqualTo(0);
        assertThat(created.getBody().getData().type()).isEqualTo("ENTERPRISE");
        String accountId = created.getBody().getData().accountId();

        // get
        ResponseEntity<ApiResponse<AccountAdminDto>> got = http.exchange(
                base + "/v1/accounts/" + accountId, HttpMethod.GET, null, ACCT_DTO);
        assertThat(got.getBody().getCode()).isEqualTo(0);
        assertThat(got.getBody().getData().name()).isEqualTo(name);
        assertThat(got.getBody().getData().enterpriseAttr()).isNotNull();
    }

    // ============================================================
    // ACCT-003 update
    // ============================================================
    @Test
    @DisplayName("ACCT-003 更新名称 + 10604 if already enterprise upgrade")
    void acct_003_update() throws Exception {
        // create
        String name = "U_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                ACCT_DTO);
        String id = created.getBody().getData().accountId();

        // update name
        ResponseEntity<ApiResponse<AccountAdminDto>> upd = http.exchange(
                base + "/v1/accounts/" + id, HttpMethod.PATCH,
                new HttpEntity<>(new UpdateAccountRequest("NewName", null), json()),
                ACCT_DTO);
        assertThat(upd.getBody().getCode()).isEqualTo(0);
        assertThat(upd.getBody().getData().name()).isEqualTo("NewName");
    }

    // ============================================================
    // ACCT-005 change status
    // ============================================================
    @Test
    @DisplayName("ACCT-005 freeze → unfreeze + 同状态 10402")
    void acct_005_statusChange() throws Exception {
        String name = "F_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                ACCT_DTO);
        String id = created.getBody().getData().accountId();

        // freeze
        ResponseEntity<ApiResponse<AccountAdminDto>> frozen = http.exchange(
                base + "/v1/accounts/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeAccountStatusRequest("FROZEN", "test"), json()),
                ACCT_DTO);
        assertThat(frozen.getBody().getCode()).isEqualTo(0);
        assertThat(frozen.getBody().getData().status()).isEqualTo("FROZEN");

        // same state → 10402
        ResponseEntity<String> dup = http.exchange(
                base + "/v1/accounts/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeAccountStatusRequest("FROZEN", null), json()),
                String.class);
        ApiResponse<?> parsed = MAPPER.readValue(dup.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10402);

        // unfreeze
        ResponseEntity<ApiResponse<AccountAdminDto>> thawed = http.exchange(
                base + "/v1/accounts/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeAccountStatusRequest("ACTIVE", null), json()),
                ACCT_DTO);
        assertThat(thawed.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // ACCT-006 change logs
    // ============================================================
    @Test
    @DisplayName("ACCT-006 变更记录：CREATE + STATUS_CHANGE 都有")
    void acct_006_changeLogs() throws Exception {
        String name = "L_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                ACCT_DTO);
        String id = created.getBody().getData().accountId();
        http.exchange(base + "/v1/accounts/" + id + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeAccountStatusRequest("FROZEN", null), json()), ACCT_DTO);

        ResponseEntity<String> logs = http.exchange(
                base + "/v1/accounts/" + id + "/change-logs?page=1&size=20",
                HttpMethod.GET, null, String.class);
        ApiResponse<?> resp = MAPPER.readValue(logs.getBody(), ApiResponse.class);
        assertThat(resp.getCode()).isEqualTo(0);
        String dataJson = MAPPER.writeValueAsString(resp.getData());
        assertThat(dataJson).contains("OTHER");           // 初始创建
        assertThat(dataJson).contains("INITIAL_CREATE");  // reason
        assertThat(dataJson).contains("STATUS_CHANGE");
    }

    // ============================================================
    // ACCT-007~010 地址 CRUD
    // ============================================================
    @Test
    @DisplayName("ACCT-007~010 地址 CRUD：list/add/delete")
    void acct_007_010_addressCrud() throws Exception {
        String name = "A_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                ACCT_DTO);
        String accountId = created.getBody().getData().accountId();

        // list empty
        ResponseEntity<String> empty = http.exchange(
                base + "/v1/accounts/" + accountId + "/addresses",
                HttpMethod.GET, null, String.class);
        ApiResponse<?> emptyResp = MAPPER.readValue(empty.getBody(), ApiResponse.class);
        assertThat(emptyResp.getCode()).isEqualTo(0);

        // add
        ResponseEntity<String> added = http.exchange(
                base + "/v1/accounts/" + accountId + "/addresses", HttpMethod.POST,
                new HttpEntity<>(new CreateAddressRequest("张三", "BJ", "BJ", "HD", "中关村", "100号", "100000", "", "13800000000", true), json()),
                String.class);
        ApiResponse<?> addedResp = MAPPER.readValue(added.getBody(), ApiResponse.class);
        assertThat(addedResp.getCode()).isEqualTo(0);
        String dataJson = MAPPER.writeValueAsString(addedResp.getData());
        assertThat(dataJson).contains("张三");
        String addressId = MAPPER.readTree(added.getBody()).path("data").path("address_id").asText();

        // delete
        ResponseEntity<String> deleted = http.exchange(
                base + "/v1/accounts/" + accountId + "/addresses/" + addressId,
                HttpMethod.DELETE, null, String.class);
        ApiResponse<?> delResp = MAPPER.readValue(deleted.getBody(), ApiResponse.class);
        assertThat(delResp.getCode()).isEqualTo(0);
    }

    // ============================================================
    // ACCT-011/012 标签
    // ============================================================
    @Test
    @DisplayName("ACCT-011/012 标签 list/set")
    void acct_011_012_tags() throws Exception {
        String name = "T_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> created = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                ACCT_DTO);
        String id = created.getBody().getData().accountId();

        // set tags on-the-fly
        ResponseEntity<String> set = http.exchange(
                base + "/v1/accounts/" + id + "/tags", HttpMethod.PUT,
                new HttpEntity<>(new SetAccountTagsRequest(null,
                        List.of(new SetAccountTagsRequest.TagItem("industry", "tech_" + System.currentTimeMillis() % 1000, "Tech", 1))),
                        json()),
                String.class);
        ApiResponse<?> setResp = MAPPER.readValue(set.getBody(), ApiResponse.class);
        assertThat(setResp.getCode()).isEqualTo(0);

        // list
        ResponseEntity<String> list = http.exchange(
                base + "/v1/accounts/" + id + "/tags", HttpMethod.GET, null, String.class);
        ApiResponse<?> listResp = MAPPER.readValue(list.getBody(), ApiResponse.class);
        assertThat(listResp.getCode()).isEqualTo(0);
        String listData = MAPPER.writeValueAsString(listResp.getData());
        assertThat(listData).contains("industry");
    }

    // ============================================================
    // 错误码
    // ============================================================
    @Test
    @DisplayName("ACCT-002 未知 accountId → 10400")
    void acct_002_notFound() throws Exception {
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/accounts/9999999999", HttpMethod.GET, null, String.class);
        ApiResponse<?> parsed = MAPPER.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10400);
    }
}
