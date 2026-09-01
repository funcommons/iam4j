package fun.commons.iam4j.identity.transport.impl;

import fun.commons.framework4j.signature.util.SignatureUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.lang.NonNull;
import org.springframework.util.DigestUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * S2S 出站签名拦截器（借鉴 benefit4j AuthenticatedHttpTransport 装饰器思路，
 * 以 RestTemplate ClientHttpRequestInterceptor 形式实现 — 与 fwk transport 接口形状解耦）。
 *
 * <p>对全部远端调用注入 mc-java-security §6 签名四头：
 * {@code X-Access-Key / X-Timestamp / X-Nonce / X-Signature}，
 * 签名串 = METHOD\\nPATH\\nTIMESTAMP\\nNONCE\\nBODY_MD5（SignatureUtil.buildStringToSign）。
 * 仅在 mode=remote 且配置 remote-access-key/remote-secret 时注册。
 */
@Slf4j
public class S2sSignatureInterceptor implements ClientHttpRequestInterceptor {

    private final String accessKey;
    private final String secret;

    public S2sSignatureInterceptor(String accessKey, String secret) {
        this.accessKey = accessKey;
        this.secret = secret;
    }

    @Override
    public @NonNull ClientHttpResponse intercept(@NonNull HttpRequest request, @NonNull byte[] body,
                                                 @NonNull ClientHttpRequestExecution execution) throws IOException {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString();
        String path = request.getURI().getPath();
        String bodyMd5 = DigestUtils.md5DigestAsHex(body);

        String stringToSign = SignatureUtil.buildStringToSign(
                request.getMethod().name(), path, timestamp, nonce, bodyMd5);
        String signature = SignatureUtil.sign(secret, stringToSign);

        request.getHeaders().set("X-Access-Key", accessKey);
        request.getHeaders().set("X-Timestamp", timestamp);
        request.getHeaders().set("X-Nonce", nonce);
        request.getHeaders().set("X-Signature", signature);

        return execution.execute(request, body);
    }
}
