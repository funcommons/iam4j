package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.IamPlatformAuditLogDO;
import fun.commons.iam4j.identity.entity.IamPlatformDO;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.IamPlatformAuditLogMapper;
import fun.commons.iam4j.identity.mapper.IamPlatformMapper;
import fun.commons.iam4j.identity.service.impl.IamPlatformServiceImpl;
import fun.commons.iam4j.identity.util.IdUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * IamPlatformServiceImpl 单元测试 — 14 case 覆盖 7 API happy + error 路径。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("IamPlatformServiceImpl — 7 API 单元测试")
class IamPlatformServiceImplTest {

    @Mock IamPlatformMapper platformMapper;
    @Mock IamPlatformAuditLogMapper auditLogMapper;

    IamPlatformServiceImpl service;
    private MockedStatic<IdUtils> idUtilsMock;

    @BeforeEach
    void setUp() {
        idUtilsMock = Mockito.mockStatic(IdUtils.class);
        idUtilsMock.when(IdUtils::nextId).thenReturn(5000L);
        service = new IamPlatformServiceImpl(platformMapper, auditLogMapper);
    }

    @AfterEach
    void tearDown() {
        idUtilsMock.close();
    }

    private IamPlatformDO platformFixture(long id, boolean active) {
        IamPlatformDO p = new IamPlatformDO();
        p.setId(id);
        p.setPlatformType("wechat");
        p.setPlatformName("微信");
        p.setBindCountLimit(3);
        p.setSortOrder(10);
        p.setIsActive(active);
        p.setPlatformExtJson("{\"appId\":\"wx123\"}");
        p.setRemark("test");
        p.setCreatedBy(0L);
        p.setUpdatedBy(0L);
        return p;
    }

    // ============================================================
    // PLAT-001
    // ============================================================
    @Nested
    @DisplayName("PLAT-001 列出活跃平台")
    class ListActive {
        @Test
        void listActivePlatforms_returnsMappedList() {
            when(platformMapper.selectList(any())).thenReturn(List.of(platformFixture(1L, true)));

            List<PlatformDto> out = service.listActivePlatforms();

            assertThat(out).hasSize(1);
            assertThat(out.get(0).platformId()).isEqualTo("1");
            assertThat(out.get(0).isActive()).isTrue();
        }

        @Test
        void listActivePlatforms_empty_returnsEmpty() {
            when(platformMapper.selectList(any())).thenReturn(List.of());

            assertThat(service.listActivePlatforms()).isEmpty();
        }
    }

    // ============================================================
    // PLAT-002
    // ============================================================
    @Test
    @DisplayName("PLAT-002 getByType happy")
    void getByType_happyPath() {
        when(platformMapper.selectByType("wechat")).thenReturn(platformFixture(1L, true));
        PlatformDto out = service.getByType("wechat");
        assertThat(out.platformType()).isEqualTo("wechat");
    }

    @Test
    @DisplayName("PLAT-002 getByType not found → 10400")
    void getByType_notFound_throws() {
        when(platformMapper.selectByType("unknown")).thenReturn(null);
        assertThatThrownBy(() -> service.getByType("unknown"))
                .isInstanceOf(IamBizException.class);
    }

    // ============================================================
    // PLAT-003
    // ============================================================
    @Nested
    @DisplayName("PLAT-003 管理列表")
    class AdminList {
        @Test
        void adminList_noFilter_returnsPage() {
            when(platformMapper.selectAdminPage(any(), eq(null), eq("ALL")))
                    .thenReturn(new Page<IamPlatformDO>(1, 20).setRecords(List.of(platformFixture(1L, true))));

            IPage<PlatformAdminDto> out = service.adminList(new PlatformListQuery(null, "ALL", 1, 20));

            assertThat(out.getRecords()).hasSize(1);
            assertThat(out.getRecords().get(0).hasPlatformExt()).isTrue();
        }

        @Test
        void adminList_keywordFilter() {
            when(platformMapper.selectAdminPage(any(), eq("we"), any())).thenReturn(new Page<>());
            service.adminList(new PlatformListQuery("we", "ALL", 1, 20));
            verify(platformMapper).selectAdminPage(any(), eq("we"), eq("ALL"));
        }

        @Test
        void adminList_activeStatusFilter() {
            when(platformMapper.selectAdminPage(any(), eq(null), eq("ACTIVE"))).thenReturn(new Page<>());
            service.adminList(new PlatformListQuery(null, "ACTIVE", 1, 20));
            verify(platformMapper).selectAdminPage(any(), eq(null), eq("ACTIVE"));
        }
    }

    // ============================================================
    // PLAT-004
    // ============================================================
    @Nested
    @DisplayName("PLAT-004 创建")
    class Create {
        @Test
        void create_happyPath_insertsAndWritesAudit() {
            when(platformMapper.selectByType("douyin")).thenReturn(null);
            when(platformMapper.insert(any())).thenReturn(1);
            when(auditLogMapper.insert(any())).thenReturn(1);

            PlatformAdminDto out = service.create(new CreatePlatformRequest(
                    "douyin", "抖音", "https://icon", 3, 10,
                    Map.of("clientId", "abc"), "remark"));

            assertThat(out.platformType()).isEqualTo("douyin");
            assertThat(out.hasPlatformExt()).isTrue();
            assertThat(out.platformExtSize()).isGreaterThan(0);

            ArgumentCaptor<IamPlatformAuditLogDO> logCap = ArgumentCaptor.forClass(IamPlatformAuditLogDO.class);
            verify(auditLogMapper).insert(logCap.capture());
            assertThat(logCap.getValue().getAction()).isEqualTo("CREATE");
        }

        @Test
        void create_duplicateType_throwsUniqueConflict() {
            when(platformMapper.selectByType("wechat")).thenReturn(platformFixture(1L, true));

            assertThatThrownBy(() -> service.create(new CreatePlatformRequest(
                    "wechat", "微信", null, 1, 0, null, null)))
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("平台标识");
        }

        @Test
        void create_nullPlatformExt_setsEmpty() {
            when(platformMapper.selectByType("x")).thenReturn(null);
            when(platformMapper.insert(any())).thenReturn(1);
            when(auditLogMapper.insert(any())).thenReturn(1);

            PlatformAdminDto out = service.create(new CreatePlatformRequest(
                    "x", "X", null, 1, 0, null, null));

            assertThat(out.hasPlatformExt()).isFalse();
            assertThat(out.platformExtSize()).isEqualTo(0);
        }
    }

    // ============================================================
    // PLAT-005
    // ============================================================
    @Nested
    @DisplayName("PLAT-005 更新")
    class Update {
        @Test
        void update_happyPath_writesAuditWithBeforeAfter() {
            when(platformMapper.selectActiveById(1L)).thenReturn(platformFixture(1L, true));
            when(platformMapper.updateById(any())).thenReturn(1);
            when(auditLogMapper.insert(any())).thenReturn(1);

            PlatformAdminDto out = service.update("1", new UpdatePlatformRequest(
                    "新名字", null, null, null, null, "新备注"));

            assertThat(out.platformName()).isEqualTo("新名字");
            assertThat(out.remark()).isEqualTo("新备注");

            ArgumentCaptor<IamPlatformAuditLogDO> logCap = ArgumentCaptor.forClass(IamPlatformAuditLogDO.class);
            verify(auditLogMapper).insert(logCap.capture());
            assertThat(logCap.getValue().getAction()).isEqualTo("UPDATE");
            assertThat(logCap.getValue().getBeforeValue()).contains("\"platform_name\":\"微信\"");
            assertThat(logCap.getValue().getAfterValue()).contains("\"platform_name\":\"新名字\"");
        }

        @Test
        void update_notFound_throwsNotFound() {
            when(platformMapper.selectActiveById(99L)).thenReturn(null);
            assertThatThrownBy(() -> service.update("99", new UpdatePlatformRequest(
                    "x", null, null, null, null, null)))
                    .isInstanceOf(IamBizException.class);
        }
    }

    // ============================================================
    // PLAT-006
    // ============================================================
    @Nested
    @DisplayName("PLAT-006 上下架")
    class ChangeStatus {
        @Test
        void changeStatus_activate_writesAudit() {
            when(platformMapper.selectActiveById(1L)).thenReturn(platformFixture(1L, false));
            when(platformMapper.updateById(any())).thenReturn(1);
            when(auditLogMapper.insert(any())).thenReturn(1);

            PlatformAdminDto out = service.changeStatus("1",
                    new ChangePlatformStatusRequest("ACTIVATE", "ready"));

            assertThat(out.isActive()).isTrue();
            ArgumentCaptor<IamPlatformAuditLogDO> logCap = ArgumentCaptor.forClass(IamPlatformAuditLogDO.class);
            verify(auditLogMapper).insert(logCap.capture());
            assertThat(logCap.getValue().getAction()).isEqualTo("ACTIVATE");
        }

        @Test
        void changeStatus_deactivate_writesAudit() {
            when(platformMapper.selectActiveById(1L)).thenReturn(platformFixture(1L, true));
            when(platformMapper.updateById(any())).thenReturn(1);
            when(auditLogMapper.insert(any())).thenReturn(1);

            PlatformAdminDto out = service.changeStatus("1",
                    new ChangePlatformStatusRequest("DEACTIVATE", "compliance"));

            assertThat(out.isActive()).isFalse();
            verify(auditLogMapper, atLeastOnce()).insert(any());
        }

        @Test
        void changeStatus_alreadyActive_throwsStateConflict() {
            when(platformMapper.selectActiveById(1L)).thenReturn(platformFixture(1L, true));

            assertThatThrownBy(() -> service.changeStatus("1",
                    new ChangePlatformStatusRequest("ACTIVATE", null)))
                    .isInstanceOf(IamBizException.class)
                    .hasMessageContaining("已上架");
        }
    }

    // ============================================================
    // PLAT-007
    // ============================================================
    @Test
    @DisplayName("PLAT-007 listAuditLogs returns paged")
    void listAuditLogs_returnsPaged() {
        IamPlatformAuditLogDO log = new IamPlatformAuditLogDO();
        log.setId(9001L);
        log.setPlatformId(1L);
        log.setAction("CREATE");
        log.setBeforeValue("{}");
        log.setAfterValue("{\"platform_type\":\"wechat\"}");
        log.setOperatorId(0L);
        log.setOperatorIp("127.0.0.1");
        when(auditLogMapper.selectAuditByPlatformId(any(), eq(1L)))
                .thenReturn(new Page<IamPlatformAuditLogDO>(1, 20).setRecords(List.of(log)));

        IPage<PlatformAuditLogDto> out = service.listAuditLogs(new PlatformAuditLogQuery(1L, 1, 20));

        assertThat(out.getRecords()).hasSize(1);
        assertThat(out.getRecords().get(0).action()).isEqualTo("CREATE");
        assertThat(out.getRecords().get(0).afterValue()).containsKey("platform_type");
    }
}
