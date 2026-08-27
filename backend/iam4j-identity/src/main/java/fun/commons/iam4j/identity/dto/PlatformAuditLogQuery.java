package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** PLAT-007 审计日志 query */
public record PlatformAuditLogQuery(
        @NotNull Long platformId,
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer size
) {}
