package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Size;

/**
 * REAL-011 审批通过 body（Admin S2S）。
 */
public record ApproveChangeRequest(
        @Size(max = 255) String note
) {}
