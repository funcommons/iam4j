package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 平台接入凭证 — 对应 iami_platform_credential（V8）。
 *
 * <p>{@code secretHash} 只存 SHA-256；明文 secret 仅在签发/轮换响应里返回一次。
 * 一平台同时至多一张 ACTIVE（部分唯一索引 uk_plat_cred_one_active），
 * 轮换 = 旧行 REVOKED + rotated_from_id 指向旧行。
 */
@Getter
@Setter
@TableName("iami_platform_credential")
public class IamPlatformCredentialDO {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_REVOKED = "REVOKED";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long platformId;
    private String accessKey;
    private String secretHash;
    /** AES-GCM(kms) 可逆密文 — HMAC 验签需还原密钥 */
    private byte[] secretEncrypted;
    private String scopes;
    private String callbackDomains;
    private String status;
    private Long rotatedFromId;
    private OffsetDateTime lastRotatedAt;
    private Long createdBy;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
