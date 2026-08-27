package fun.commons.iam4j.sample.controller;

import fun.commons.iam4j.identity.dto.UserDto;
import fun.commons.iam4j.sample.service.SampleOrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 业务方自己的 Order Controller — 演示业务方代码怎么用 IAM 客户端。
 *
 * <p>本 Controller 与 IAM 的 Controller 完全独立：
 * <ul>
 *   <li>本路径 /api/orders/* 是业务方定义的</li>
 *   <li>内部调 {@link SampleOrderService#getOrCreate} 调 IAM 的 {@code IamUserClient}（local 模式 → Java 直调）</li>
 *   <li>IAM 自己的 Controller 在 {@code /v1/users/*}（由 starter 自动装配，{@code enable-api=true} 才注册）</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class SampleOrderController {

    private final SampleOrderService orderService;

    @GetMapping("/resolve-user")
    public UserDto resolveUser(
            @RequestParam String userId,
            @RequestParam(required = false, defaultValue = "demo") String nickname,
            @RequestParam(required = false, defaultValue = "13800000000") String phone
    ) {
        return orderService.getOrCreate(userId, nickname, phone);
    }
}
