package fun.commons.iam4j.identity.client;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.util.List;

/**
 * 三方平台字典客户端 — 7 API。
 * <p>业务方实现 {@code @Primary} 可覆盖默认（参考 iam4j-sample-business-app 的 MyIamUserServiceImpl）。
 */
public interface IamPlatformClient {

    List<PlatformDto> listActivePlatforms();

    PlatformDto getByType(String platformType);

    IPage<PlatformAdminDto> adminList(PlatformListQuery q);

    PlatformAdminDto create(CreatePlatformRequest req);

    PlatformAdminDto update(String platformId, UpdatePlatformRequest req);

    PlatformAdminDto changeStatus(String platformId, ChangePlatformStatusRequest req);

    IPage<PlatformAuditLogDto> listAuditLogs(PlatformAuditLogQuery q);
}
