package fun.commons.iam4j.identity.client;

import fun.commons.iam4j.identity.dto.*;

import java.util.List;
import java.util.Optional;

/**
 * 用户域门面接口 — 业务方 {@code @Autowired IamUserClient} 直调，模式透明。
 */
public interface IamUserClient {

    UserDto create(CreateUserRequest req);

    /** 查询用户。不存在抛 ApiException(NOT_FOUND)。 */
    UserDto getById(String id);

    /** 编程式查询 — 不存在返回 empty，避免异常控制流。 */
    Optional<UserDto> findById(String id);

    /** USER-020 手机号解析用户（邀请/绑定）；未注册/格式非法返回 empty。 */
    Optional<UserResolveDto> resolveByPhone(String phone);

    UserDto update(String id, UpdateUserRequest req);

    UserPhoneDto bindPhone(String userId, BindPhoneRequest req);

    void unbindPhone(String userId, String phoneId);

    UserEmailDto bindEmail(String userId, BindEmailRequest req);

    void unbindEmail(String userId, String emailId);

    List<UserThirdPartyBindDto> listThirdPartyBinds(String userId);

    UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req);

    void unbindThirdParty(String userId, String bindId);

    List<UserTagDto> listTags(String userId);

    void setTags(String userId, SetUserTagsRequest req);

    void deleteTag(String userId, String tagName);

    List<UserAccountDto> listAccounts(String userId);

    UserDefaultAccountDto getDefaultAccount(String userId);

    UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req);

    void changeStatus(String userId, ChangeUserStatusRequest req);

    MergeUsersResponse merge(MergeUsersRequest req);

    RealNameStatusDto getRealNameStatus(String userId);
}