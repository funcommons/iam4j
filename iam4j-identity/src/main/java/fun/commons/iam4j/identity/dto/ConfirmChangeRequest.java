package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotNull;

/**
 * REAL-010 双验确认 body。
 * <p>confirm_role: NEW_LEGAL_PERSON / OLD_LEGAL_PERSON / OWNER（按 change_type 决定必填项）。
 * <p>agreed: true=同意 / false=拒绝。
 */
public record ConfirmChangeRequest(
        @NotNull @JsonProperty("confirm_role") String confirmRole,
        @NotNull Boolean agreed
) {}
