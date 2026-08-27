package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Map;

/** PLAT-004 创建平台 body */
public record CreatePlatformRequest(
        @NotBlank
        @Pattern(regexp = "^[a-z][a-z0-9_]{1,49}$",
                 message = "platform_type 必须小写字母/数字/下划线，2-50 字符")
        String platformType,

        @NotBlank @Size(max = 100) String platformName,

        @Size(max = 255) String iconUrl,

        @Min(1) @Max(99) Integer bindCountLimit,

        @Min(0) Integer sortOrder,

        Map<String, Object> platformExt,

        @Size(max = 255) String remark
) {}
