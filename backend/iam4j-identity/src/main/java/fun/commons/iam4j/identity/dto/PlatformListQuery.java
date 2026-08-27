package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** PLAT-003 管理列表 query 参数 */
public record PlatformListQuery(
        String keyword,         // LIKE platform_type OR platform_name
        String status,          // ACTIVE / INACTIVE / ALL
        @Min(1) Integer page,   // 默认 1
        @Min(1) @Max(100) Integer size  // 默认 20
) {}
