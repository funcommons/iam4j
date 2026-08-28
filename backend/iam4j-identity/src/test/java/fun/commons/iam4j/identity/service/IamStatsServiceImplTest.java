package fun.commons.iam4j.identity.service.impl;

import fun.commons.iam4j.identity.dto.ConsoleStatsDto;
import fun.commons.iam4j.identity.mapper.IamStatsMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

/**
 * IamStatsServiceImpl — 统计聚合行 → DTO 归一化（Map 行形态防御）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("控制台统计服务")
class IamStatsServiceImplTest {

    @Mock
    IamStatsMapper mapper;

    @InjectMocks
    IamStatsServiceImpl service;

    private static Map<String, Object> row(Object... kv) {
        Map<String, Object> m = new HashMap<>();
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], kv[i + 1]);
        return m;
    }

    @Test
    @DisplayName("全量映射：totals + 日期/类型/Top 账户三组行归一化")
    void maps_all_sections() {
        when(mapper.countUsers()).thenReturn(11L);
        when(mapper.countAccounts()).thenReturn(7L);
        when(mapper.countMemberships()).thenReturn(30L);
        when(mapper.countPendingRealNameChanges()).thenReturn(2L);
        when(mapper.countPendingInvitations()).thenReturn(4L);
        when(mapper.usersCreatedDaily()).thenReturn(List.of(
                row("day", "2026-08-01", "total", 3L),
                row("day", null, "total", null)));          // null 容错分支
        when(mapper.accountTypeDistribution()).thenReturn(List.of(
                row("type", "PERSONAL", "total", 5L),
                row("type", null, "total", 2L)));
        when(mapper.topAccountsByMembers()).thenReturn(List.of(
                row("account_id", 100L, "name", "企业A", "total", 9L),
                row("account_id", "not-a-number", "name", "脏数据行", "total", 1L)));

        ConsoleStatsDto dto = service.consoleStats();

        assertThat(dto.totals()).isEqualTo(new ConsoleStatsDto.Totals(11, 7, 30, 2, 4));
        assertThat(dto.usersCreatedDaily()).containsExactly(
                new ConsoleStatsDto.DailyCount("2026-08-01", 3),
                new ConsoleStatsDto.DailyCount("", 0));          // null→"" / 0
        assertThat(dto.accountTypeDistribution()).containsExactly(
                new ConsoleStatsDto.TypeCount("PERSONAL", 5),
                new ConsoleStatsDto.TypeCount("", 2));
        assertThat(dto.topAccountsByMembers()).containsExactly(
                new ConsoleStatsDto.AccountMemberCount(100L, "企业A", 9),
                new ConsoleStatsDto.AccountMemberCount(null, "脏数据行", 1)); // 非 Number → null
    }

    @Test
    @DisplayName("空库：三组列表为空、计数全 0")
    void empty_database_returns_empty_lists() {
        when(mapper.usersCreatedDaily()).thenReturn(List.of());
        when(mapper.accountTypeDistribution()).thenReturn(List.of());
        when(mapper.topAccountsByMembers()).thenReturn(List.of());

        ConsoleStatsDto dto = service.consoleStats();

        assertThat(dto.totals()).isEqualTo(new ConsoleStatsDto.Totals(0, 0, 0, 0, 0));
        assertThat(dto.usersCreatedDaily()).isEmpty();
        assertThat(dto.accountTypeDistribution()).isEmpty();
        assertThat(dto.topAccountsByMembers()).isEmpty();
    }
}
