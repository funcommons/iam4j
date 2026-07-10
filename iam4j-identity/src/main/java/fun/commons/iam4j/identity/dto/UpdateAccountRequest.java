package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Size;

import java.util.Map;

/** ACCT-003 更新账户 — 全部 optional */
public record UpdateAccountRequest(
        @Size(min = 1, max = 100) String name,
        Map<String, Object> attributes
) {}
