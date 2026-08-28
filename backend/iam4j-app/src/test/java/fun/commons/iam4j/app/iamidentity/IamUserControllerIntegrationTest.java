package fun.commons.iam4j.app.iamidentity;

import fun.commons.iam4j.identity.dto.*;
import fun.commons.framework4j.web.ApiResponse;
import org.junit.jupiter.api.*;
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
 * IamUserController 17 endpoint 集成测试 — 端到端跑通 HTTP → Service → DB → HTTP 链路。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
        "iam4j.security.allow-default-secrets=true",
        "framework4j.access-token.enabled=false,framework4j.access-token.path-patterns=",})
@ActiveProfiles("service")
@DisplayName("IamUserController — 17 endpoint 集成测试")
class IamUserControllerIntegrationTest {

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

    private String base;
    private String phone;
    private String userId;

    private static final ParameterizedTypeReference<ApiResponse<UserDto>> USER_DTO = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<UserPhoneDto>> PHONE_DTO = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<UserEmailDto>> EMAIL_DTO = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<UserThirdPartyBindDto>> BIND_DTO = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<List<UserThirdPartyBindDto>>> BIND_LIST = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<List<UserTagDto>>> TAG_LIST = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<List<UserAccountDto>>> ACCOUNT_LIST = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<UserResolveDto>> RESOLVE_DTO = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<UserDefaultAccountDto>> DEFAULT_ACCT = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<RealNameStatusDto>> RN_STATUS = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<MergeUsersResponse>> MERGE_RESP = new ParameterizedTypeReference<>() {};
    private static final ParameterizedTypeReference<ApiResponse<Void>> VOID_RESP = new ParameterizedTypeReference<>() {};

    @BeforeEach
    void setUp() {
        base = "http://localhost:" + port;
        // 保证 11 位（prefix 3 位 + 后 8 位补零）— 避免 System.currentTimeMillis() 末 8 位 < 10^7 时变 10 位
        phone = "139" + String.format("%08d", System.currentTimeMillis() % 100000000L);
        ResponseEntity<ApiResponse<UserDto>> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("测试_" + phone, phone, "https://cdn/x.png", Map.of("vip", true)), json()),
                USER_DTO);
        assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        userId = resp.getBody().getData().userId();
    }

    private HttpHeaders json() {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        return h;
    }

    // ============================================================
    // USER-001/002/003
    // ============================================================
    @Test
    @DisplayName("USER-001/002/003 创建→查询→更新")
    void user_001_002_003() {
        ResponseEntity<ApiResponse<UserDto>> got = http.exchange(
                base + "/v1/users/" + userId, HttpMethod.GET, null, USER_DTO);
        assertThat(got.getBody().getCode()).isEqualTo(0);
        assertThat(got.getBody().getData().userId()).isEqualTo(userId);
        assertThat(got.getBody().getData().phoneMasked()).isEqualTo(maskPhone(phone));

        ResponseEntity<ApiResponse<UserDto>> upd = http.exchange(
                base + "/v1/users/" + userId, HttpMethod.PATCH,
                new HttpEntity<>(new UpdateUserRequest("改名", null, null), json()), USER_DTO);
        assertThat(upd.getBody().getCode()).isEqualTo(0);
        assertThat(upd.getBody().getData().nickname()).isEqualTo("改名");
    }

    // ============================================================
    // USER-004/005
    // ============================================================
    @Test
    @DisplayName("USER-004/005 绑第二个手机 → 解绑")
    void user_004_005() {
        String phone2 = "138" + String.format("%08d", System.currentTimeMillis() % 100000000L);
        ResponseEntity<ApiResponse<UserPhoneDto>> bind = http.exchange(
                base + "/v1/users/" + userId + "/phones", HttpMethod.POST,
                new HttpEntity<>(new BindPhoneRequest(phone2, false), json()), PHONE_DTO);
        assertThat(bind.getBody().getCode()).isEqualTo(0);
        assertThat(bind.getBody().getData().phoneMasked()).isEqualTo(maskPhone(phone2));

        ResponseEntity<ApiResponse<Void>> unb = http.exchange(
                base + "/v1/users/" + userId + "/phones/" + bind.getBody().getData().phoneId(),
                HttpMethod.DELETE, null, VOID_RESP);
        assertThat(unb.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // USER-006/007
    // ============================================================
    @Test
    @DisplayName("USER-006/007 绑邮箱 → 解绑")
    void user_006_007() {
        String email = "u" + System.currentTimeMillis() + "@test.com";
        ResponseEntity<ApiResponse<UserEmailDto>> bind = http.exchange(
                base + "/v1/users/" + userId + "/emails", HttpMethod.POST,
                new HttpEntity<>(new BindEmailRequest(email, false), json()), EMAIL_DTO);
        assertThat(bind.getBody().getCode()).isEqualTo(0);

        ResponseEntity<ApiResponse<Void>> unb = http.exchange(
                base + "/v1/users/" + userId + "/emails/" + bind.getBody().getData().emailId(),
                HttpMethod.DELETE, null, VOID_RESP);
        assertThat(unb.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // USER-008
    // ============================================================
    @Test
    @DisplayName("USER-008 查三方绑定空列表")
    void user_008() {
        ResponseEntity<ApiResponse<List<UserThirdPartyBindDto>>> resp = http.exchange(
                base + "/v1/users/" + userId + "/third-party-binds", HttpMethod.GET, null, BIND_LIST);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData()).isEmpty();
    }

    // ============================================================
    // USER-009 平台字典未预置 → 10402
    // ============================================================
    @Test
    @DisplayName("USER-009 绑定未知平台 → 10402 STATE_CONFLICT")
    void user_009_unknownPlatform() {
        ResponseEntity<ApiResponse<UserThirdPartyBindDto>> resp = http.exchange(
                base + "/v1/users/" + userId + "/third-party-binds", HttpMethod.POST,
                new HttpEntity<>(new BindThirdPartyRequest("nonexistent_platform", "uid_x", null, "x", null, null), json()),
                BIND_DTO);
        assertThat(resp.getBody().getCode()).isEqualTo(10402);
    }

    // ============================================================
    // USER-011/012/013
    // ============================================================
    @Test
    @DisplayName("USER-012/011/013 标签 CRUD")
    void user_011_012_013() {
        SetUserTagsRequest setReq = new SetUserTagsRequest(List.of(
                new SetUserTagsRequest.Item("interest", "music"),
                new SetUserTagsRequest.Item("interest", "sports")));
        ResponseEntity<ApiResponse<Void>> set = http.exchange(
                base + "/v1/users/" + userId + "/tags", HttpMethod.PUT,
                new HttpEntity<>(setReq, json()), VOID_RESP);
        assertThat(set.getBody().getCode()).isEqualTo(0);

        ResponseEntity<ApiResponse<List<UserTagDto>>> list = http.exchange(
                base + "/v1/users/" + userId + "/tags", HttpMethod.GET, null, TAG_LIST);
        assertThat(list.getBody().getData()).hasSize(2);

        ResponseEntity<ApiResponse<Void>> del = http.exchange(
                base + "/v1/users/" + userId + "/tags/interest:music", HttpMethod.DELETE, null, VOID_RESP);
        assertThat(del.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // USER-014/015
    // ============================================================
    @Test
    @DisplayName("USER-015 默认账户：USER-001 自动建的个人号")
    void user_015() {
        ResponseEntity<ApiResponse<UserDefaultAccountDto>> resp = http.exchange(
                base + "/v1/users/" + userId + "/default-account", HttpMethod.GET, null, DEFAULT_ACCT);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().type()).isEqualTo("PERSONAL");
    }

    // ============================================================
    // USER-014 列账户（用户无 membership → 空）
    // ============================================================
    @Test
    @DisplayName("USER-014 列账户")
    void user_014() {
        ResponseEntity<ApiResponse<List<UserAccountDto>>> resp = http.exchange(
                base + "/v1/users/" + userId + "/accounts", HttpMethod.GET, null, ACCOUNT_LIST);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // USER-017
    // ============================================================
    @Test
    @DisplayName("USER-017 冻结 → 解冻")
    void user_017_freezeUnfreeze() {
        ResponseEntity<ApiResponse<Void>> freeze = http.exchange(
                base + "/v1/users/" + userId + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeUserStatusRequest("FREEZE", "test"), json()), VOID_RESP);
        assertThat(freeze.getBody().getCode()).isEqualTo(0);

        ResponseEntity<ApiResponse<UserDto>> got = http.exchange(
                base + "/v1/users/" + userId, HttpMethod.GET, null, USER_DTO);
        assertThat(got.getBody().getData().status()).isEqualTo("FROZEN");

        ResponseEntity<ApiResponse<Void>> unfreeze = http.exchange(
                base + "/v1/users/" + userId + "/status", HttpMethod.PATCH,
                new HttpEntity<>(new ChangeUserStatusRequest("UNFREEZE", null), json()), VOID_RESP);
        assertThat(unfreeze.getBody().getCode()).isEqualTo(0);
    }

    // ============================================================
    // USER-018 合并
    // ============================================================
    @Test
    @DisplayName("USER-018 source → target 合并")
    void user_018_merge() {
        String sourcePhone = "137" + String.format("%08d", System.currentTimeMillis() % 100000000L);
        ResponseEntity<ApiResponse<UserDto>> src = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("source_" + sourcePhone, sourcePhone, null, null), json()), USER_DTO);
        String sourceId = src.getBody().getData().userId();

        ResponseEntity<ApiResponse<MergeUsersResponse>> resp = http.exchange(
                base + "/v1/users/merge", HttpMethod.POST,
                new HttpEntity<>(new MergeUsersRequest(sourceId, userId, "SKIP", "test"), json()), MERGE_RESP);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().sourceStatus()).isEqualTo("CANCELLED");
        assertThat(resp.getBody().getData().mergedItems().phones()).isEqualTo(1);
    }

    // ============================================================
    // USER-019
    // ============================================================
    @Test
    @DisplayName("USER-019 新用户未实名 → is_verified=false")
    void user_019() {
        ResponseEntity<ApiResponse<RealNameStatusDto>> resp = http.exchange(
                base + "/v1/users/" + userId + "/real-name/status", HttpMethod.GET, null, RN_STATUS);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().isVerified()).isFalse();
    }

    // ============================================================
    // 错误场景
    // ============================================================
    @Test
    @DisplayName("USER-001 重复手机 → 10401")
    void user_001_duplicatePhone() {
        ResponseEntity<ApiResponse<UserDto>> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("dup", phone, null, null), json()), USER_DTO);
        assertThat(resp.getBody().getCode()).isEqualTo(10401);
    }

    @Test
    @DisplayName("USER-001 手机号格式错 → 非 0")
    void user_001_badPhoneFormat() {
        ResponseEntity<ApiResponse<UserDto>> resp = http.exchange(
                base + "/v1/users", HttpMethod.POST,
                new HttpEntity<>(new CreateUserRequest("bad", "12345", null, null), json()), USER_DTO);
        assertThat(resp.getBody().getCode()).isNotEqualTo(0);
    }

    // ============================================================
    // USER-020 手机号解析
    // ============================================================
    @Test
    @DisplayName("USER-020 已注册手机号 → 返回最小视图")
    void user_020_resolveByPhone() {
        ResponseEntity<ApiResponse<UserResolveDto>> resp = http.exchange(
                base + "/v1/users/resolve?phone=" + phone, HttpMethod.GET, null, RESOLVE_DTO);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData().userId()).isEqualTo(userId);
    }

    @Test
    @DisplayName("USER-020 未注册手机号 → data=null（不抛 404）")
    void user_020_resolveUnknownPhone() {
        ResponseEntity<ApiResponse<UserResolveDto>> resp = http.exchange(
                base + "/v1/users/resolve?phone=13899990000", HttpMethod.GET, null, RESOLVE_DTO);
        assertThat(resp.getBody().getCode()).isEqualTo(0);
        assertThat(resp.getBody().getData()).isNull();
    }

    private static String maskPhone(String phone) {
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}