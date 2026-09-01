package fun.commons.iam4j.identity.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Data
@Validated
@ConfigurationProperties(prefix = "iam4j.identity")
public class IamIdentityProperties {

    @NotBlank
    @Pattern(regexp = "^(local|remote)$",
             message = "iam4j.identity.mode must be either 'local' or 'remote'")
    private String mode = "local";

    private String remoteUrl;

    private boolean enableApi = false;

    private int connectTimeoutMs = 3000;
    private int readTimeoutMs = 5000;

    /** R2 出站签名：mode=remote 时对全部远端调用注入 S2S 签名四头（对端 SecretProvider 验签） */
    private String remoteAccessKey;
    private String remoteSecret;
}
