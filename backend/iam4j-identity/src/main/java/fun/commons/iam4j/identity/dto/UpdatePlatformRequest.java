package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** PLAT-005 更新平台 body — 全部 optional */
public record UpdatePlatformRequest(
        @Size(min = 1, max = 100) String platformName,

        @Size(max = 255) String iconUrl,

        @Min(1) @Max(99) Integer bindCountLimit,

        @Min(0) Integer sortOrder,

        Map<String, Object> platformExt,

        @Size(max = 255) String remark
) {}
