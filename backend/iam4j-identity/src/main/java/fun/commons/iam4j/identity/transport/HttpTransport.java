package fun.commons.iam4j.identity.transport;

import com.fasterxml.jackson.core.type.TypeReference;

/**
 * HTTP 传输抽象 — 业务方可在不修改 RemoteIamUserClient 的前提下替换实现。
 */
public interface HttpTransport {

    <T, R> R post(String url, T requestPayload, Class<R> responseType);

    <R> R get(String url, Class<R> responseType);

    /** PATCH 支持 — PLAT-005/006 等部分更新场景 */
    <T, R> R patch(String url, T requestPayload, Class<R> responseType);

    /**
     * GET 泛型响应 — 用于 List / IPage 等带泛型参数的返回类型（P1-5 修复）。
     * <p>RestTemplateHttpTransport 实现用 ParameterizedTypeReference + ObjectMapper 反序列化。
     * <p>示例：{@code http.getForType(url, new TypeReference<ApiResponse<List<RoleDto>>>() {})}
     */
    <R> R getForType(String url, TypeReference<R> responseType);
}
