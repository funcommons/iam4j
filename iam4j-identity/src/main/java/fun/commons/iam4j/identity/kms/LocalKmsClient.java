package fun.commons.iam4j.identity.kms;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;

/**
 * 本地 KMS 桩实现 — 启动时从 {@code ~/.iam4j/kms.key} 读 32 字节 AES-256 key；
 * 不存在则用 {@link SecureRandom} 生成新 key 写入（一次性）。
 *
 * <p><b>仅用于开发/测试。</b>生产请实现 {@code EnvKmsClient} / {@code AwsKmsClient}，
 * 密钥从环境变量或云 KMS 拉取，禁止落盘。
 */
@Slf4j
public class LocalKmsClient implements KmsClient {

    private static final Path KEY_FILE = Path.of(System.getProperty("user.home"), ".iam4j", "kms.key");

    /** 业务方注入用；与直接调 {@link #getOrCreateKey()} 结果等价 */
    public static byte[] getOrCreateKey() {
        try {
            if (Files.exists(KEY_FILE) && Files.size(KEY_FILE) >= 32) {
                byte[] raw = Files.readAllBytes(KEY_FILE);
                if (raw.length == 32) return raw;
                log.warn("kms.key length={} (expect 32), regenerating", raw.length);
            }
            Files.createDirectories(KEY_FILE.getParent());
            byte[] raw = new byte[32];
            new SecureRandom().nextBytes(raw);
            Files.write(KEY_FILE, raw);
            log.info("KMS stub: generated new AES-256 key at {}", KEY_FILE);
            return raw;
        } catch (IOException e) {
            throw new IllegalStateException("LocalKmsClient — failed to read/write " + KEY_FILE, e);
        }
    }

    private final byte[] key;

    public LocalKmsClient() {
        this.key = getOrCreateKey();
    }

    @Override
    public byte[] getAesKey() {
        return key.clone();
    }

    @Override
    public String keyAlias() {
        return "LocalKmsClient(" + KEY_FILE + ")";
    }

    @Override
    public void rotate() {
        try {
            Files.deleteIfExists(KEY_FILE);
        } catch (IOException e) {
            throw new IllegalStateException("rotate failed", e);
        }
        throw new UnsupportedOperationException(
                "LocalKmsClient.rotate — key already regenerated on next JVM start (current process holds in-memory copy)");
    }
}
