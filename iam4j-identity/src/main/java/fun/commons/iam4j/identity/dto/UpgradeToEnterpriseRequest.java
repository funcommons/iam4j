package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** ACCT-004 升级企业号 body */
public record UpgradeToEnterpriseRequest(
        @NotBlank @Size(max = 100) String enterpriseName,
        @Size(max = 50) String industry,
        @Size(max = 50) String province,
        @Size(max = 50) String city
) {}
