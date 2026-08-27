package fun.commons.iam4j.identity.controller;

import fun.commons.framework4j.accesstoken.annotation.RequiresToken;
import fun.commons.framework4j.web.ApiResponse;
import fun.commons.iam4j.identity.dto.ConsoleStatsDto;
import fun.commons.iam4j.identity.service.IamStatsService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 控制台统计（STAT-001）— Dashboard 首屏只读聚合。
 *
 * <p>仅管理端角色可读：SUPER_ADMIN / PLATFORM_ADMIN（ACCOUNT_ADMIN 只见本账户，
 * 无跨域统计意义，故不授权）。
 *
 * <ul>
 *   <li>GET /v1/stats/console — totals + 近 30 天用户增长 + 账户类型分布 + 成员 Top 账户</li>
 * </ul>
 */
@RestController
@RequestMapping("/v1/stats")
@ConditionalOnProperty(name = "iam4j.identity.enable-api", havingValue = "true", matchIfMissing = false)
public class IamStatsController {

    private final IamStatsService statsService;

    public IamStatsController(IamStatsService statsService) {
        this.statsService = statsService;
    }

    @RequiresToken(value = "WEB", anyRole = {"SUPER_ADMIN", "PLATFORM_ADMIN"})
    @GetMapping("/console")
    public ApiResponse<ConsoleStatsDto> consoleStats() {
        return ApiResponse.success(statsService.consoleStats());
    }
}
