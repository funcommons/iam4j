package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.audit.annotation.Auditable;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.service.IamOutboxService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 事件外发（P1-1 Outbox）— 投递触发端点（部署侧 crontab 周期调用）。
 *
 * <p>仅 SUPER_ADMIN；未启用（iam4j.outbox.enabled=false）返回 10402。
 * GET 列表暂不提供（排障直接查 iami_event_outbox 表）。
 *
 * <ul>
 *   <li>POST /v1/admin/outbox/dispatch — 投递一批（≤batch-size），返回处理条数</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/admin/outbox")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamOutboxController {

    private final IamOutboxService outboxService;

    public IamOutboxController(IamOutboxService outboxService) {
        this.outboxService = outboxService;
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN"})
    @Auditable(action = "OUTBOX_DISPATCH", targetType = "event_outbox")
    @PostMapping("/dispatch")
    public ApiResponse<Integer> dispatch() {
        return ApiResponse.success(outboxService.dispatchBatch());
    }
}
