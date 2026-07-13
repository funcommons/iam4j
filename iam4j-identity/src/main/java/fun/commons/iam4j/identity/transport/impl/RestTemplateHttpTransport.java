package fun.commons.iam4j.identity.transport.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.iam4j.identity.transport.HttpTransport;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

public class RestTemplateHttpTransport implements HttpTransport {

    private final RestTemplate restTemplate;
    private final ObjectMapper mapper = new ObjectMapper();

    public RestTemplateHttpTransport(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    @Override
    public <T, R> R post(String url, T requestPayload, Class<R> responseType) {
        return restTemplate.postForObject(url, requestPayload, responseType);
    }

    @Override
    public <R> R get(String url, Class<R> responseType) {
        return restTemplate.getForObject(url, responseType);
    }

    @Override
    public <T, R> R patch(String url, T requestPayload, Class<R> responseType) {
        return restTemplate.exchange(url, HttpMethod.PATCH,
                new HttpEntity<>(requestPayload), responseType).getBody();
    }

    /**
     * GET 泛型响应 — P1-5 修复。用 RestTemplate 拿 String，再 Jackson 反序列化到 TypeReference。
     * <p>RestTemplate 默认 Jackson converter 不支持 ParameterizedTypeReference + ApiResponse&lt;List&lt;T&gt;&gt;，
     * 因为 converter 会用 raw type 丢失泛型。手动反序列化更稳。
     */
    @Override
    public <R> R getForType(String url, TypeReference<R> responseType) {
        ResponseEntity<String> resp = restTemplate.getForEntity(url, String.class);
        String body = resp.getBody();
        if (body == null) return null;
        try {
            return mapper.readValue(body, responseType);
        } catch (Exception e) {
            throw new RuntimeException("getForType 反序列化失败: " + e.getMessage(), e);
        }
    }

    public static RestTemplate buildRestTemplate(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectMs);
        factory.setReadTimeout(readMs);
        return new RestTemplate(factory);
    }
}
