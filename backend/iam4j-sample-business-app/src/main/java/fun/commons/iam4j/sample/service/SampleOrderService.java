package fun.commons.iam4j.sample.service;

import fun.commons.iam4j.identity.client.IamUserClient;
import fun.commons.iam4j.identity.dto.CreateUserRequest;
import fun.commons.iam4j.identity.dto.UserDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * 业务方 Sample — 注入 {@link IamUserClient}（业务方不用关心 local 还是 remote），
 * 调 3 步：查用户 → 创建用户（如果不存在）→ 通知订单服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SampleOrderService {

    private final IamUserClient userClient;

    /** 业务方调用 1：只用 Java，自动走 LocalIamUserClient，同进程，0 网络 */
    public UserDto getOrCreate(String userId, String nickname, String phone) {
        Optional<UserDto> existing = userClient.findById(userId);
        if (existing.isPresent() && !"UNKNOWN".equals(existing.get().status())) {
            log.info("[sample] reusing existing user {}", userId);
            return existing.get();
        }

        CreateUserRequest req = new CreateUserRequest(nickname, phone, null, null);
        log.info("[sample] creating new user via IamUserClient (local Java call)");
        return userClient.create(req);
    }
}
