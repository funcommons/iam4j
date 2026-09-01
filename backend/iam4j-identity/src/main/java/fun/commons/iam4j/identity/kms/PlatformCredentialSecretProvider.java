package fun.commons.iam4j.identity.kms;

import fun.commons.framework4j.signature.service.SecretProvider;
import fun.commons.framework4j.sensitive.util.AesGcmCryptoUtil;
import fun.commons.iam4j.identity.entity.IamPlatformCredentialDO;
import fun.commons.iam4j.identity.mapper.IamPlatformCredentialMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 平台接入密钥提供者（借鉴 benefit4j BenefitTenantSecretProvider 模式）。
 *
 * <p>覆盖 framework4j-signature 默认 InMemorySecretProvider：以请求头 X-Access-Key
 * 定位 ACTIVE 平台凭证，还原 AES 密文得到 HMAC 密钥，供 SignatureInterceptor
 * 对 /v1/platform/** 入站请求验签。
 */
@Slf4j
@Component
public class PlatformCredentialSecretProvider implements SecretProvider {

    private final IamPlatformCredentialMapper credentialMapper;
    private final KmsClient kmsClient;

    public PlatformCredentialSecretProvider(IamPlatformCredentialMapper credentialMapper, KmsClient kmsClient) {
        this.credentialMapper = credentialMapper;
        this.kmsClient = kmsClient;
    }

    @Override
    public String getSecret(String accessKey) {
        if (accessKey == null || accessKey.isBlank()) return null;
        try {
            IamPlatformCredentialDO cred = credentialMapper.selectActiveByAccessKey(accessKey);
            if (cred == null || cred.getSecretEncrypted() == null) return null;
            return AesGcmCryptoUtil.decrypt(kmsClient.getAesKey(),
                    new String(cred.getSecretEncrypted(), StandardCharsets.UTF_8));
        } catch (Exception e) {
            log.warn("[platform-cred] getSecret 失败 accessKey={}: {}", accessKey, e.getMessage());
            return null;
        }
    }
}
