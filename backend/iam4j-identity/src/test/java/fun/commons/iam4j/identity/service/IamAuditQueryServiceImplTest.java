package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.AuditLogDto;
import fun.commons.iam4j.identity.dto.AuditLogQuery;
import fun.commons.iam4j.identity.mapper.IamAuditQueryMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * IamAuditQueryServiceImpl — 五源审计归一化与分页。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("统一审计查询服务")
class IamAuditQueryServiceImplTest {

    @Mock
    IamAuditQueryMapper mapper;

    @InjectMocks
    IamAuditQueryServiceImpl service;

    private static Map<String, Object> row(String source, String action, OffsetDateTime at) {
        Map<String, Object> m = new HashMap<>();
        m.put("source", source);
        m.put("action", action);
        m.put("target_id", "1001");
        m.put("actor_id", "7");
        m.put("summary", "ok");
        m.put("trace_id", null);
        m.put("created_at", at);
        return m;
    }

    @Test
    @DisplayName("默认分页参数 + 行→DTO 归一化（null 值转空串）")
    void search_maps_rows() {
        OffsetDateTime now = OffsetDateTime.now();
        when(mapper.count(isNull(), isNull(), isNull(), isNull(), isNull())).thenReturn(1L);
        when(mapper.search(isNull(), isNull(), isNull(), isNull(), isNull(), eq(20), eq(0)))
                .thenReturn(List.of(row("ACCOUNT", "STATUS_CHANGE", now)));

        IPage<AuditLogDto> page = service.search(new AuditLogQuery(null, null, null, null, null, null, null));

        assertThat(page.getTotal()).isEqualTo(1);
        AuditLogDto dto = page.getRecords().get(0);
        assertThat(dto.source()).isEqualTo("ACCOUNT");
        assertThat(dto.action()).isEqualTo("STATUS_CHANGE");
        assertThat(dto.actorId()).isEqualTo("7");
        assertThat(dto.summary()).isEqualTo("ok");
        assertThat(dto.traceId()).isEmpty();
        assertThat(dto.createdAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("toTime 三形态：OffsetDateTime / java.sql.Timestamp / java.util.Date / null")
    void toTime_variants() {
        OffsetDateTime now = OffsetDateTime.now();
        java.sql.Timestamp ts = java.sql.Timestamp.from(now.toInstant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        java.util.Date date = new java.util.Date(now.toInstant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS).toEpochMilli());

        Map<String, Object> withTs = row("ACCOUNT", "A2", now);
        withTs.put("created_at", ts);
        Map<String, Object> withDate = row("MEMBERSHIP", "A3", now);
        withDate.put("created_at", date);
        Map<String, Object> withNull = row("PLATFORM", "A4", null);

        when(mapper.count(isNull(), isNull(), isNull(), isNull(), isNull())).thenReturn(4L);
        when(mapper.search(isNull(), isNull(), isNull(), isNull(), isNull(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of(row("ACCOUNT", "A1", now), withTs, withDate, withNull));

        List<AuditLogDto> records = service.search(new AuditLogQuery(null, null, null, null, null, 1, 20)).getRecords();

        assertThat(records).hasSize(4);
        assertThat(records.get(0).createdAt()).isEqualTo(now);
        assertThat(records.get(1).createdAt().toInstant()).isEqualTo(now.toInstant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        assertThat(records.get(2).createdAt().toInstant()).isEqualTo(now.toInstant().truncatedTo(java.time.temporal.ChronoUnit.MILLIS));
        assertThat(records.get(3).createdAt()).isNull();
    }

    @Test
    @DisplayName("total=0 → 不发起明细查询，空页返回")
    void zero_total_skips_search() {
        when(mapper.count(eq("MEMBERSHIP"), eq("REMOVE"), eq(9L), any(), any())).thenReturn(0L);

        IPage<AuditLogDto> page = service.search(new AuditLogQuery(
                "MEMBERSHIP", "REMOVE", 9L,
                OffsetDateTime.now().minusDays(1), OffsetDateTime.now(), 2, 50));

        assertThat(page.getTotal()).isZero();
        assertThat(page.getRecords()).isEmpty();
        assertThat(page.getCurrent()).isEqualTo(2);
        verify(mapper, never()).search(any(), any(), any(), any(), any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }
}
