package fun.commons.iam4j.identity.kms;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.*;

/**
 * LocalKmsClient — 启动生成 + 重启一致性。
 */
@DisplayName("LocalKmsClient")
class LocalKmsClientTest {

    @Test
    @DisplayName("首次启动生成 32 字节 key，重启读取一致")
    void generate_thenReload_returnsSameKey() throws Exception {
        Path tmp = Path.of(System.getProperty("user.home"), ".iam4j", "kms.key");
        byte[] first = LocalKmsClient.getOrCreateKey();
        assertThat(first).hasSize(32);

        byte[] second = LocalKmsClient.getOrCreateKey();
        assertThat(second).isEqualTo(first);

        assertThat(Files.exists(tmp)).isTrue();
    }

    @Test
    @DisplayName("KmsClient bean 返回 32 字节 AES key")
    void instance_returns32Bytes() {
        KmsClient client = new LocalKmsClient();
        byte[] key = client.getAesKey();
        assertThat(key).isNotNull().hasSize(32);
        assertThat(client.keyAlias()).startsWith("LocalKmsClient(");
    }
}
