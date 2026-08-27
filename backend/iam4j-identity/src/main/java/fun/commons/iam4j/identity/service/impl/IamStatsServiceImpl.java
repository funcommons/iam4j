package fun.commons.iam4j.identity.service.impl;

import fun.commons.iam4j.identity.dto.ConsoleStatsDto;
import fun.commons.iam4j.identity.mapper.IamStatsMapper;
import fun.commons.iam4j.identity.service.IamStatsService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class IamStatsServiceImpl implements IamStatsService {

    private final IamStatsMapper statsMapper;

    public IamStatsServiceImpl(IamStatsMapper statsMapper) {
        this.statsMapper = statsMapper;
    }

    @Override
    public ConsoleStatsDto consoleStats() {
        ConsoleStatsDto.Totals totals = new ConsoleStatsDto.Totals(
                statsMapper.countUsers(),
                statsMapper.countAccounts(),
                statsMapper.countMemberships(),
                statsMapper.countPendingRealNameChanges(),
                statsMapper.countPendingInvitations());

        List<ConsoleStatsDto.DailyCount> daily = statsMapper.usersCreatedDaily().stream()
                .map(row -> new ConsoleStatsDto.DailyCount(str(row.get("day")), num(row.get("total"))))
                .toList();

        List<ConsoleStatsDto.TypeCount> typeDist = statsMapper.accountTypeDistribution().stream()
                .map(row -> new ConsoleStatsDto.TypeCount(str(row.get("type")), num(row.get("total"))))
                .toList();

        List<ConsoleStatsDto.AccountMemberCount> topAccounts = statsMapper.topAccountsByMembers().stream()
                .map(row -> new ConsoleStatsDto.AccountMemberCount(
                        row.get("account_id") instanceof Number n ? n.longValue() : null,
                        str(row.get("name")), num(row.get("total"))))
                .toList();

        return new ConsoleStatsDto(totals, daily, typeDist, topAccounts);
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static long num(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }
}
