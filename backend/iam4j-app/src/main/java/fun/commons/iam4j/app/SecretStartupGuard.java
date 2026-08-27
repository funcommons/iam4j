package fun.commons.iam4j.app;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 生产密钥 fail-fast 校验（P0 安全加固）。
 *
 * <p>service 部署模式下，framework4j 的 JWT secret / hash salt / AES key 若仍是
 * application.yml 里的 {@code change-me-...} 默认值（或为空），直接拒绝启动 —
 * 避免带着可预测密钥上线后 token 可被伪造、字段密文可被解密。
 *
 * <p>本地/测试可显式放开：{@code iam4j.security.allow-default-secrets=true}。
 */
@Slf4j
@Component
@RequiredArgsConstructor
@org.springframework.context.annotation.Profile("service")
@ConditionalOnProperty(name = "iam4j.security.allow-default-secrets", havingValue = "false", matchIfMissing = true)
public class SecretStartupGuard {

    private final Environment env;

    @PostConstruct
    void verify() {
        Map<String, String> secrets = new LinkedHashMap<>();
        secrets.put("framework4j.access-token.secret-key", "JWT secret");
        secrets.put("framework4j.access-token.hash-salt", "token hash salt");
        secrets.put("framework4j.sensitive.encryption-key", "AES encryption key");
        secrets.put("iam4j.auth.operator-key", "operator key");

        for (Map.Entry<String, String> e : secrets.entrySet()) {
            String v = env.getProperty(e.getKey());
            if (v == null || v.isBlank() || v.startsWith("change-me")) {
                throw new IllegalStateException(String.format(
                        "[iam4j] 检测到不安全的默认密钥：%s（%s 为空或 change-me 前缀）。"
                                + "生产环境必须通过环境变量注入真实密钥；本地测试可设 iam4j.security.allow-default-secrets=true 放开。",
                        e.getValue(), e.getKey()));
            }
        }
        log.info("[iam4j] 密钥 fail-fast 校验通过（3 项均非默认值）");
    }
}
