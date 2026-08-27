package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/** MEMB-018~020 批量操作部分成功响应 */
public record BatchMembersResponse(
        @JsonProperty("successes") List<Success> successes,
        @JsonProperty("failures") List<Failure> failures,
        @JsonProperty("success_count") Integer successCount,
        @JsonProperty("failure_count") Integer failureCount
) {
    public record Success(
            String key,
            @JsonProperty("user_id") String userId,
            @JsonProperty("membership_id") String membershipId,
            String status
    ) {}

    public record Failure(
            String key,
            @JsonProperty("error_code") Integer errorCode,
            String message
    ) {}
}
