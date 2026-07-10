package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Pattern;

/** MEMB-021 批量导出 query */
public record BatchExportQuery(
        @Pattern(regexp = "^(csv|json)$", message = "format 必须是 csv 或 json")
        String format,
        String status,
        Long roleId
) {}
