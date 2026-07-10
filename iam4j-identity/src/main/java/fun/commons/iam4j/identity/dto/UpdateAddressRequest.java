package fun.commons.iam4j.identity.dto;

import jakarta.validation.constraints.Size;

/** ACCT-009 更新地址 body */
public record UpdateAddressRequest(
        @Size(max = 50) String recipient,
        @Size(max = 50) String province,
        @Size(max = 50) String city,
        @Size(max = 50) String district,
        @Size(max = 100) String street,
        @Size(max = 255) String detail,
        @Size(max = 20) String postalCode,
        @Size(max = 50) String coordinate,
        @Size(max = 50) String contactPhone,
        Boolean isDefault
) {}
