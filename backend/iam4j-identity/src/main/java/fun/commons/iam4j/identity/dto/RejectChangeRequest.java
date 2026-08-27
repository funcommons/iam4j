package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * REAL-012 拒绝 body（Admin S2S）。
 */
public record RejectChangeRequest(
        @NotBlank @Size(max = 255) String reason
) {}
