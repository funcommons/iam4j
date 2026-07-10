package fun.commons.iam4j.identity.transport.impl;

import fun.commons.iam4j.identity.transport.HttpTransport;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

public class RestTemplateHttpTransport implements HttpTransport {

    private final RestTemplate restTemplate;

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

    public static RestTemplate buildRestTemplate(int connectMs, int readMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectMs);
        factory.setReadTimeout(readMs);
        return new RestTemplate(factory);
    }
}
