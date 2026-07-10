package fun.commons.iam4j.identity.transport;

/**
 * HTTP 传输抽象 — 业务方可在不修改 RemoteIamUserClient 的前提下替换实现。
 */
public interface HttpTransport {

    <T, R> R post(String url, T requestPayload, Class<R> responseType);

    <R> R get(String url, Class<R> responseType);

    /** PATCH 支持 — PLAT-005/006 等部分更新场景 */
    <T, R> R patch(String url, T requestPayload, Class<R> responseType);
}
