package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** REAL-008 列表 query */
public record ChangeLogQuery(
        String changeType,
        String approvalStatus,
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer size
) {}
