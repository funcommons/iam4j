package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

/** REAL-003 响应 */
public record UserRealNameLogDto(
        @JsonProperty("log_id") String logId,
        @JsonProperty("user_id") String userId,
        @JsonProperty("verified_at") Long verifiedAt,
        @JsonProperty("process_data") Map<String, Object> processData
) {}
