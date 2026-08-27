package fun.commons.iam4j.identity.client.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.client.IamPlatformClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

import java.util.List;

/**
 * mode=remote 实现 — 经 HttpTransport 调到远程 iam4j-identity 服务。
 * <p>P1-5 修复：paged/list 方法用 {@code http.getForType(url, TypeReference)} 反序列化泛型响应。
 */
public class RemoteIamPlatformClient implements IamPlatformClient {

    private final String remoteUrl;
    private final HttpTransport http;

    public RemoteIamPlatformClient(String remoteUrl, HttpTransport http) {
        this.remoteUrl = remoteUrl;
        this.http = http;
    }

    @Override public List<PlatformDto> listActivePlatforms() {
        return http.getForType(remoteUrl + "/v1/third-party-platforms",
                new TypeReference<ApiResponse<List<PlatformDto>>>() {}).getData();
    }

    @Override public PlatformDto getByType(String platformType) {
        return http.get(remoteUrl + "/v1/third-party-platforms/" + platformType, PlatformDto.class);
    }

    @Override public com.baomidou.mybatisplus.core.metadata.IPage<PlatformAdminDto> adminList(PlatformListQuery q) {
        String url = remoteUrl + "/v1/admin/third-party-platforms?page=" + q.page() + "&size=" + q.size();
        if (q.keyword() != null) url += "&keyword=" + q.keyword();
        if (q.status() != null) url += "&status=" + q.status();
        return http.getForType(url, new TypeReference<ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<PlatformAdminDto>>>() {}).getData();
    }

    @Override public PlatformAdminDto create(CreatePlatformRequest req) {
        return http.post(remoteUrl + "/v1/admin/third-party-platforms", req, PlatformAdminDto.class);
    }

    @Override public PlatformAdminDto update(String platformId, UpdatePlatformRequest req) {
        return http.patch(remoteUrl + "/v1/admin/third-party-platforms/" + platformId, req, PlatformAdminDto.class);
    }

    @Override public PlatformAdminDto changeStatus(String platformId, ChangePlatformStatusRequest req) {
        return http.patch(remoteUrl + "/v1/admin/third-party-platforms/" + platformId + "/status", req, PlatformAdminDto.class);
    }

    @Override public com.baomidou.mybatisplus.core.metadata.IPage<PlatformAuditLogDto> listAuditLogs(PlatformAuditLogQuery q) {
        String url = remoteUrl + "/v1/admin/third-party-platforms/audit-logs?page=" + q.page() + "&size=" + q.size();
        return http.getForType(url, new TypeReference<ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<PlatformAuditLogDto>>>() {}).getData();
    }
}
