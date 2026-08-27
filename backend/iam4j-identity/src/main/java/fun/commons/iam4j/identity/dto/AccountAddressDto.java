package fun.commons.iam4j.identity.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** ACCT-007/008/009/010 地址响应 */
public record AccountAddressDto(
        @JsonProperty("address_id") String addressId,
        @JsonProperty("account_id") String accountId,
        String province,
        String city,
        String district,
        String street,
        String detail,
        @JsonProperty("postal_code") String postalCode,
        String coordinate,
        String recipient,
        @JsonProperty("contact_phone") String contactPhone,
        @JsonProperty("is_default") Boolean isDefault,
        @JsonProperty("created_at") Long createdAt
) {}
