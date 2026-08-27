package fun.commons.iam4j.identity.controller;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.AuditLogDto;
import fun.commons.iam4j.identity.dto.AuditLogQuery;
import fun.commons.iam4j.identity.service.IamAuditQueryService;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 统一审计中心（AUDIT-001）— 五源审计的跨域只读查询。
 *
 * <p>P1-4：把散落在账户 change-logs / 实名变更 / 成员审计 / 平台审计 /
 * 框架 @Auditable（hash 链）中的记录归一为统一查询面（来源/动作/操作人/时间段过滤），
 * 供控制台 AuditCenter 页与调用方导出对账使用。
 *
 * <p>仅管理端角色可读：SUPER_ADMIN / PLATFORM_ADMIN（ACCOUNT_ADMIN 只见本账户
 * 域数据，统一视图存在跨账户信息，不放权；域内审计仍走各自端点）。
 *
 * <ul>
 *   <li>GET /v1/audit/logs — source/action/actor/from/to 过滤 + 分页</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/audit")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamAuditController {

    private final IamAuditQueryService auditService;

    public IamAuditController(IamAuditQueryService auditService) {
        this.auditService = auditService;
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @GetMapping("/logs")
    public ApiResponse<IPage<AuditLogDto>> logs(@Valid @ModelAttribute AuditLogQuery query) {
        return ApiResponse.success(auditService.search(query));
    }
}
