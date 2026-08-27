package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/**
 * REAL-006 响应。
 */
public record AccountRealNameLogDto(
        @JsonProperty("log_id") String logId,
        @JsonProperty("account_id") String accountId,
        Integer version,
        @JsonProperty("verified_at") Long verifiedAt,
        @JsonProperty("process_data") Map<String, Object> processData
) {}
