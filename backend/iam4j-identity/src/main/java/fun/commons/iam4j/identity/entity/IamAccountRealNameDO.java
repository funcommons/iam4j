package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户实名（版本化）— iami_account_real_name（PK (account_id, version)）。
 * <p>credit_no_encrypted BYTEA 存 AesGcmCryptoUtil 加密密文；credit_no_hash 是 SHA-256 hex。
 * <p>uk_credit_no_current PARTIAL UNIQUE 保证同一证件号在所有 is_current=true 中唯一。
 */
@Getter
@Setter
@TableName(value = "iami_account_real_name", autoResultMap = true)
public class IamAccountRealNameDO {

    @TableId(type = IdType.INPUT)  // accountId 是 PK 之一
    private Long accountId;
    private Integer version;
    private Long legalPersonUserId;
    private String creditNoHash;
    private byte[] creditNoEncrypted;
    private String fullName;
    private String businessScope;
    private OffsetDateTime verifiedAt;
    private OffsetDateTime updatedAt;
    private Boolean isCurrent;
    private OffsetDateTime createdAt;
}
