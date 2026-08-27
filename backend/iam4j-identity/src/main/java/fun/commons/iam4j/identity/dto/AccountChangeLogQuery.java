package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** ACCT-006 列表 query */
public record AccountChangeLogQuery(
        String changeType,    // TYPE_UPGRADE / NAME_CHANGE / STATUS_CHANGE / OTHER
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer size
) {}
