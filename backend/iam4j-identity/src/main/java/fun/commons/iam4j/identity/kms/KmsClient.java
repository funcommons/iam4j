package fun.commons.iam4j.identity.kms;

/**
 * KMS 密钥装载器接口 — 解耦 AES 密钥来源（生产可换 AWS KMS / Vault / 国产化 KMS）。
 *
 * <p>生产建议实现 {@code AwsKmsClient} / {@code VaultKmsClient}；本仓库默认提供
 * {@link LocalKmsClient} 从 {@code ~/.iam4j/kms.key} 读写 32 字节随机 AES-256 key。
 */
public interface KmsClient {

    /** AES-256 key（32 字节）— 用于 {@code framework4j.sensitive.AesGcmCryptoUtil} 加解密。 */
    byte[] getAesKey();

    /** 用于日志展示的别名（不暴露密钥本身） */
    String keyAlias();

    /** 强制重新生成密钥并写回（如需轮换 — 当前简化版本未实现，需手动删 kms.key）。 */
    void rotate();
}
