package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.audit.annotation.Auditable;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.service.IamRetentionService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 数据留存（P2-3）— 注销用户 PII 匿名化，运维显式触发。
 *
 * <p>仅 SUPER_ADMIN（销毁性操作不给管理端其他角色）；
 * 未启用（iam4j.retention.enabled=false）时返回 10402。调度策略（cron）
 * 由部署侧 crontab 调本端点实现，不在应用内内置定时器。
 *
 * <ul>
 *   <li>POST /v1/admin/retention/anonymize-cancelled — 处理一批（≤batch-size）</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/admin/retention")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamRetentionController {

    private final IamRetentionService retentionService;

    public IamRetentionController(IamRetentionService retentionService) {
        this.retentionService = retentionService;
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN"})
    @Auditable(action = "RETENTION_ANONYMIZE", targetType = "user")
    @PostMapping("/anonymize-cancelled")
    public ApiResponse<Integer> anonymizeCancelled() {
        return ApiResponse.success(retentionService.anonymizeExpiredCancelledUsers());
    }
}
