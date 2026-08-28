package fun.commons.iam4j.sample.config;

import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 业务方自提供的 {@link IamUserService} 实现 — 用 @Primary 覆盖核心默认实现。
 *
 * <p>脚手架阶段只覆盖 create() 用 UUID 让测试可见 "CUSTOM_BY_SAMPLE" 标记；
 * 其余 16 方法留 stub 走核心默认。
 */
@Slf4j
@Service
@Primary
public class MyIamUserServiceImpl implements IamUserService {

    @Override
    public UserDto create(CreateUserRequest req) {
        log.info("[sample MyIamUserServiceImpl] create: nickname={}", req.nickname());
        return new UserDto(
                UUID.randomUUID().toString(),
                req.nickname(),
                req.avatarUrl() == null ? "" : req.avatarUrl(),
                "ACTIVE_FROM_SAMPLE_APP",
                "0",
                null, null, false, null,
                System.currentTimeMillis(),
                System.currentTimeMillis()
        );
    }

    @Override
    public UserDto getById(String id) {
        log.info("[sample MyIamUserServiceImpl] getById: {}", id);
        return new UserDto(id, "(from sample-app stub)", "", "CUSTOM_BY_SAMPLE",
                "0", null, null, false, null,
                System.currentTimeMillis(), null);
    }

    @Override
    public Optional<UserDto> findById(String id) {
        // stub 与 getById 保持一致 — 永远返回用户
        return Optional.of(getById(id));
    }

    @Override public UserDto update(String id, UpdateUserRequest req) { return getById(id); }
    @Override public UserPhoneDto bindPhone(String userId, BindPhoneRequest req) { return null; }
    @Override public void unbindPhone(String userId, String phoneId) {}
    @Override public UserEmailDto bindEmail(String userId, BindEmailRequest req) { return null; }
    @Override public void unbindEmail(String userId, String emailId) {}
    @Override public List<UserThirdPartyBindDto> listThirdPartyBinds(String userId) { return Collections.emptyList(); }
    @Override public UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req) { return null; }
    @Override public void unbindThirdParty(String userId, String bindId) {}
    @Override public List<UserTagDto> listTags(String userId) { return Collections.emptyList(); }
    @Override public void setTags(String userId, SetUserTagsRequest req) {}
    @Override public void deleteTag(String userId, String tagName) {}
    @Override public List<UserAccountDto> listAccounts(String userId) { return Collections.emptyList(); }
    @Override public UserDefaultAccountDto getDefaultAccount(String userId) { return null; }
    @Override public UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req) { return null; }
    @Override public void changeStatus(String userId, ChangeUserStatusRequest req) {}
    @Override public MergeUsersResponse merge(MergeUsersRequest req) { return null; }
    @Override public RealNameStatusDto getRealNameStatus(String userId) { return null; }

    @Override public Optional<UserResolveDto> resolveByPhone(String phone) { return Optional.empty(); }
}