package fun.commons.iam4j.identity.client.impl;

import fun.commons.iam4j.identity.client.IamPlatformClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

/**
 * mode=remote 实现 — 经 HttpTransport 调到远程 iam4j-identity 服务。
 *
 * <p>TODO: PLAT-001/003/007 返回 {@code List}/{@code IPage} — 当前 HttpTransport 是 plain RestTemplate，
 * 不能直接反序列化泛型接口。需下迭代给 HttpTransport 加 typed list/page 支持，或换 WebClient/Feign。
 * 暂 throw UnsupportedOperationException 直到该基础设施成熟。
 */
public class RemoteIamPlatformClient implements IamPlatformClient {

    private final String remoteUrl;
    private final HttpTransport http;

    public RemoteIamPlatformClient(String remoteUrl, HttpTransport http) {
        this.remoteUrl = remoteUrl;
        this.http = http;
    }

    private static UnsupportedOperationException notSupportedYet(String op) {
        return new UnsupportedOperationException(
                "RemoteIamPlatformClient." + op + " requires typed list/page HttpTransport support — TODO");
    }

    @Override public java.util.List<PlatformDto> listActivePlatforms() { throw notSupportedYet("listActivePlatforms"); }

    @Override public PlatformDto getByType(String platformType) {
        return http.get(remoteUrl + "/v1/third-party-platforms/" + platformType, PlatformDto.class);
    }

    @Override public com.baomidou.mybatisplus.core.metadata.IPage<PlatformAdminDto> adminList(PlatformListQuery q) {
        throw notSupportedYet("adminList");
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
        throw notSupportedYet("listAuditLogs");
    }
}
