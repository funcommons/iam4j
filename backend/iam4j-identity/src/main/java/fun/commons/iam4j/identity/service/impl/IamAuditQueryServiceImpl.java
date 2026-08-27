package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.dto.AuditLogDto;
import fun.commons.iam4j.identity.dto.AuditLogQuery;
import fun.commons.iam4j.identity.mapper.IamAuditQueryMapper;
import fun.commons.iam4j.identity.service.IamAuditQueryService;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
public class IamAuditQueryServiceImpl implements IamAuditQueryService {

    private final IamAuditQueryMapper auditMapper;

    public IamAuditQueryServiceImpl(IamAuditQueryMapper auditMapper) {
        this.auditMapper = auditMapper;
    }

    @Override
    public IPage<AuditLogDto> search(AuditLogQuery q) {
        int page = q.page() == null ? 1 : q.page();
        int size = q.size() == null ? 20 : q.size();

        long total = auditMapper.count(q.source(), q.action(), q.actor(), q.from(), q.to());
        List<AuditLogDto> records = total == 0 ? List.of()
                : auditMapper.search(q.source(), q.action(), q.actor(), q.from(), q.to(), size, (page - 1) * size)
                    .stream().map(IamAuditQueryServiceImpl::toDto).toList();

        Page<AuditLogDto> result = new Page<>(page, size, total);
        result.setRecords(records);
        return result;
    }

    private static AuditLogDto toDto(Map<String, Object> row) {
        return new AuditLogDto(
                str(row.get("source")),
                str(row.get("action")),
                str(row.get("target_id")),
                str(row.get("actor_id")),
                str(row.get("summary")),
                str(row.get("trace_id")),
                toTime(row.get("created_at")));
    }

    /** Map 行里的 TIMESTAMPTZ 可能以 OffsetDateTime 或 java.sql.Timestamp 形态返回 */
    private static OffsetDateTime toTime(Object raw) {
        if (raw instanceof OffsetDateTime t) return t;
        if (raw instanceof java.sql.Timestamp ts) return ts.toInstant().atOffset(ZoneOffset.UTC);
        if (raw instanceof java.util.Date d) return d.toInstant().atOffset(ZoneOffset.UTC);
        return null;
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
