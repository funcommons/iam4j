package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamPlatformClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamPlatformService;

import java.util.List;

/**
 * mode=local 实现 — 同进程 Java 方法调用，0 网络。
 */
public class LocalIamPlatformClient implements IamPlatformClient {

    private final IamPlatformService platformService;

    public LocalIamPlatformClient(IamPlatformService platformService) {
        this.platformService = platformService;
    }

    @Override public List<PlatformDto> listActivePlatforms() { return platformService.listActivePlatforms(); }
    @Override public PlatformDto getByType(String platformType) { return platformService.getByType(platformType); }
    @Override public IPage<PlatformAdminDto> adminList(PlatformListQuery q) { return platformService.adminList(q); }
    @Override public PlatformAdminDto create(CreatePlatformRequest req) { return platformService.create(req); }
    @Override public PlatformAdminDto update(String platformId, UpdatePlatformRequest req) { return platformService.update(platformId, req); }
    @Override public PlatformAdminDto changeStatus(String platformId, ChangePlatformStatusRequest req) { return platformService.changeStatus(platformId, req); }
    @Override public IPage<PlatformAuditLogDto> listAuditLogs(PlatformAuditLogQuery q) { return platformService.listAuditLogs(q); }
}
