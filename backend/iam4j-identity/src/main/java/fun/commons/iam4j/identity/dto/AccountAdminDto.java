package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * ACCT-002 管理响应 — 含 enterprise_attr + member_count + real_name_status。
 */
public record AccountAdminDto(
        @JsonProperty("account_id") String accountId,
        String name,
        String type,
        String status,
        @JsonProperty("enterprise_attr") EnterpriseAttrDto enterpriseAttr,
        @JsonProperty("member_count") Integer memberCount,
        @JsonProperty("real_name_status") String realNameStatus,
        @JsonProperty("created_at") Long createdAt,
        @JsonProperty("updated_at") Long updatedAt
) {
    public record EnterpriseAttrDto(
            String name,
            String industry,
            String province,
            String city
    ) {}
}
