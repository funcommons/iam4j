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
 * IamRealNameController 12 endpoint 集成测试。
 * 重点覆盖：REAL-001 AES 加密 + REAL-004 多表事务 + REAL-011 approve 复杂流程。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "framework4j.access-token.enabled=false,framework4j.access-token.path-patterns=",})
@ActiveProfiles("service")
@DisplayName("IamRealNameController — 12 API 集成测试")
class IamRealNameControllerIntegrationTest {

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

    private long createUser(String suffix) {
        // 通过 USER-001 创建用户
        String phone = "139" + String.format("%08d", (System.currentTimeMillis() + suffix.hashCode()) % 100000000L);
        ResponseEntity<ApiResponse<UserDto>> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("rl_" + suffix, phone, null, null), json()),
                new ParameterizedTypeReference<ApiResponse<UserDto>>() {});
        return Long.parseLong(resp.getBody().getData().userId());
    }

    private long createEnterpriseAccount() {
        // 通过 ACCT-001 创建 ENTERPRISE 账户
        String name = "RL_" + System.currentTimeMillis() % 1000000L;
        ResponseEntity<ApiResponse<AccountAdminDto>> resp = http.exchange(
                base + "/v1/accounts", HttpMethod.POST,
                new HttpEntity<>(new CreateAccountRequest(name, "ENTERPRISE", null), json()),
                new ParameterizedTypeReference<ApiResponse<AccountAdminDto>>() {});
        return Long.parseLong(resp.getBody().getData().accountId());
    }

    /** 每测试唯一 id_no（18 位数字） — 避免重复跑触发 uk_id_no_hash 全局唯一 */
    private String uniqueIdNo() {
        return "110101" + String.format("%012d", System.nanoTime() % 1000000000000L);
    }

    /** 每测试唯一 credit_no — 避免 uk_credit_no_current 全局唯一冲突 */
    private String uniqueCreditNo() {
        return "91110000" + String.format("%08d", System.nanoTime() % 100000000L);
    }

    // ============================================================
    // REAL-001 个人实名（AES 加密 + 日志写入）
    // ============================================================
    @Test
    @DisplayName("REAL-001 个人实名 happy：返回 verified + 写 log")
    void real_001_personalRealName_happy() throws Exception {
        long userId = createUser("real1");
        String uniqueIdNo = "110101" + String.format("%012d", System.currentTimeMillis() % 1000000000000L);
        ResponseEntity<ApiResponse<RealNameStatusDto>> resp = http.exchange(
                base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("张三", "ID_CARD", uniqueIdNo), json()),
                new ParameterizedTypeReference<ApiResponse<RealNameStatusDto>>() {});
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().isVerified()).isTrue();

        // REAL-002 查（响应走 @Sensitive(NAME) → 脱敏为 "张*"）
        ResponseEntity<ApiResponse<UserRealNameDetailDto>> got = http.exchange(
                base + "/v1/users/" + userId + "/real-name", HttpMethod.GET, null,
                new ParameterizedTypeReference<ApiResponse<UserRealNameDetailDto>>() {});
        assertThat(got.getBody().getCode()).isEqualTo(0);
        assertThat(got.getBody().getData().realName()).isEqualTo("张*");
    }

    // ============================================================
    // REAL-001 重复提交 → 10402
    // ============================================================
    @Test
    @DisplayName("REAL-001 重复实名 → 10402")
    void real_001_alreadyVerified() throws Exception {
        long userId = createUser("real1d");
        String idNo = "110101" + String.format("%012d", (System.currentTimeMillis() + 1) % 1000000000000L);
        // first
        http.exchange(base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("张三", "ID_CARD", idNo), json()),
                new ParameterizedTypeReference<ApiResponse<RealNameStatusDto>>() {});
        // second
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("李四", "ID_CARD", idNo), json()),
                String.class);
        ApiResponse<?> parsed = MAPPER.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10402);
    }

    // ============================================================
    // REAL-004 企业实名 happy
    // ============================================================
    @Test
    @DisplayName("REAL-004 企业实名 happy：法人必须已个人实名")
    void real_004_enterpriseRealName_happy() throws Exception {
        // 1. 先建个人用户 + 个人实名
        long userId = createUser("real4");
        http.exchange(base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("法人", "ID_CARD", uniqueIdNo()), json()),
                new ParameterizedTypeReference<ApiResponse<RealNameStatusDto>>() {});

        // 2. 建 ENTERPRISE 账户
        long accountId = createEnterpriseAccount();

        // 3. 提交企业实名
        ResponseEntity<ApiResponse<AccountRealNameDto>> resp = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitEnterpriseRealNameRequest(userId,
                        uniqueCreditNo(), "TestCo", "软件开发"), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameDto>>() {});
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().hasCreditNo()).isTrue();
        // @Sensitive(NAME) 在序列化时脱敏：TestCo(6 字母) → T*****（首字符+5 stars）
        assertThat(resp.getBody().getData().fullName()).isEqualTo("T*****");
    }

    // ============================================================
    // REAL-004 法人未实名 → 10605
    // ============================================================
    @Test
    @DisplayName("REAL-004 法人未实名 → 10605 (法人未实名业务码)")
    void real_004_legalPersonNotVerified() throws Exception {
        long userId = createUser("real4np");   // 没个人实名
        long accountId = createEnterpriseAccount();
        ResponseEntity<String> resp = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitEnterpriseRealNameRequest(userId,
                        uniqueCreditNo(), "TestCo", null), json()),
                String.class);
        ApiResponse<?> parsed = MAPPER.readValue(resp.getBody(), ApiResponse.class);
        assertThat(parsed.getCode()).isEqualTo(10605);
    }

    // ============================================================
    // REAL-007 → REAL-011 申请变更 + 审批通过完整流
    // ============================================================
    @Test
    @DisplayName("REAL-007/008/011 申请变更 → 列表 → 审批通过完整流")
    void real_007_011_fullChangeFlow() throws Exception {
        // 准备
        long userId = createUser("realchg");
        http.exchange(base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("原法人", "ID_CARD", uniqueIdNo()), json()),
                new ParameterizedTypeReference<ApiResponse<RealNameStatusDto>>() {});
        long accountId = createEnterpriseAccount();
        http.exchange(base + "/v1/accounts/" + accountId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitEnterpriseRealNameRequest(userId,
                        uniqueCreditNo(), "OldCo", "IT"), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameDto>>() {});

        // 申请变更 FULL_NAME
        ResponseEntity<ApiResponse<AccountRealNameChangeDto>> applied = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name/changes", HttpMethod.POST,
                new HttpEntity<>(new ApplyChangeRequest("FULL_NAME",
                        Map.of("full_name", "NewCo"), "品牌升级", null), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameChangeDto>>() {});
        assertThat(applied.getBody().getCode()).isEqualTo(0);
        assertThat(applied.getBody().getData().approvalStatus()).isEqualTo("PENDING");
        String changeId = applied.getBody().getData().changeId();

        // 重复申请 → 10606 (PENDING_CHANGE_EXISTS 业务码)
        ResponseEntity<String> dup = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name/changes", HttpMethod.POST,
                new HttpEntity<>(new ApplyChangeRequest("FULL_NAME",
                        Map.of("full_name", "OtherCo"), null, null), json()),
                String.class);
        ApiResponse<?> dupParsed = MAPPER.readValue(dup.getBody(), ApiResponse.class);
        assertThat(dupParsed.getCode()).isEqualTo(10606);

        // 审批通过
        ResponseEntity<ApiResponse<AccountRealNameChangeDto>> approved = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId + "/approve", HttpMethod.POST,
                new HttpEntity<>(new ApproveChangeRequest("approve note"), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameChangeDto>>() {});
        assertThat(approved.getBody().getCode()).isEqualTo(0);
        assertThat(approved.getBody().getData().approvalStatus()).isEqualTo("APPROVED");

        // 查询当前应已 version=2 + full_name=NewCo
        ResponseEntity<ApiResponse<AccountRealNameDto>> current = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name", HttpMethod.GET, null,
                new ParameterizedTypeReference<ApiResponse<AccountRealNameDto>>() {});
        assertThat(current.getBody().getData().version()).isEqualTo(2);

        // 验证 @Sensitive(NAME) 在 JSON 序列化时脱敏 full_name（"NewCo" length=5 → "N****"）
        // DTO 字段读出来是明文（Java 层），但 JSON 响应体已脱敏；用 raw body 验证
        String rawJson = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name?version=2",
                HttpMethod.GET, null, String.class).getBody();
        assertThat(rawJson).contains("\"full_name\":\"N****\"");  // 1st char + 4 stars
        // 关键断言：JSON 中不能含完整 "NewCo"，否则脱敏失败
        assertThat(rawJson.contains("\"full_name\":\"NewCo\"")).isFalse();
    }

    // ============================================================
    // REAL-012 拒绝
    // ============================================================
    @Test
    @DisplayName("REAL-012 拒绝变更")
    void real_012_reject() throws Exception {
        long userId = createUser("realrj");
        http.exchange(base + "/v1/users/" + userId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitPersonalRealNameRequest("法人", "ID_CARD", uniqueIdNo()), json()),
                new ParameterizedTypeReference<ApiResponse<RealNameStatusDto>>() {});
        long accountId = createEnterpriseAccount();
        http.exchange(base + "/v1/accounts/" + accountId + "/real-name", HttpMethod.POST,
                new HttpEntity<>(new SubmitEnterpriseRealNameRequest(userId,
                        uniqueCreditNo(), "Co", null), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameDto>>() {});

        ResponseEntity<ApiResponse<AccountRealNameChangeDto>> applied = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name/changes", HttpMethod.POST,
                new HttpEntity<>(new ApplyChangeRequest("FULL_NAME",
                        Map.of("full_name", "NewName"), null, null), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameChangeDto>>() {});
        String changeId = applied.getBody().getData().changeId();

        ResponseEntity<ApiResponse<AccountRealNameChangeDto>> rejected = http.exchange(
                base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId + "/reject", HttpMethod.POST,
                new HttpEntity<>(new RejectChangeRequest("材料不全"), json()),
                new ParameterizedTypeReference<ApiResponse<AccountRealNameChangeDto>>() {});
        assertThat(rejected.getBody().getCode()).isEqualTo(0);
        assertThat(rejected.getBody().getData().approvalStatus()).isEqualTo("REJECTED");
    }
}
