package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.util.List;

/**
 * 三方平台字典服务 — 7 API（PLAT-001~007）。
 */
public interface IamPlatformService {

    /** PLAT-001 业务侧：列出所有 is_active=true 平台（按 sortOrder, id） */
    List<PlatformDto> listActivePlatforms();

    /** PLAT-002 业务侧：按 platformType 查询（不限 is_active） */
    PlatformDto getByType(String platformType);

    /** PLAT-003 管理侧：分页 + keyword/status 过滤 */
    IPage<PlatformAdminDto> adminList(PlatformListQuery q);

    /** PLAT-004 管理侧：创建 */
    PlatformAdminDto create(CreatePlatformRequest req);

    /** PLAT-005 管理侧：部分字段更新 + 审计 */
    PlatformAdminDto update(String platformId, UpdatePlatformRequest req);

    /** PLAT-006 管理侧：上下架 + 审计 */
    PlatformAdminDto changeStatus(String platformId, ChangePlatformStatusRequest req);

    /** PLAT-007 管理侧：分页审计日志 */
    IPage<PlatformAuditLogDto> listAuditLogs(PlatformAuditLogQuery q);
}
