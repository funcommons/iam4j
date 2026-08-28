package fun.commons.iam4j.identity.client.impl;

import fun.commons.iam4j.identity.client.IamUserClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamUserService;

import java.util.List;
import java.util.Optional;

/**
 * mode=local 实现 — 同进程 Java 方法调用，0 网络。
 */
public class LocalIamUserClient implements IamUserClient {

    private final IamUserService userService;

    public LocalIamUserClient(IamUserService userService) {
        this.userService = userService;
    }

    @Override public UserDto create(CreateUserRequest req) { return userService.create(req); }
    @Override public UserDto getById(String id) { return userService.getById(id); }
    @Override public Optional<UserDto> findById(String id) { return userService.findById(id); }
    @Override public Optional<UserResolveDto> resolveByPhone(String phone) { return userService.resolveByPhone(phone); }
    @Override public UserDto update(String id, UpdateUserRequest req) { return userService.update(id, req); }
    @Override public UserPhoneDto bindPhone(String userId, BindPhoneRequest req) { return userService.bindPhone(userId, req); }
    @Override public void unbindPhone(String userId, String phoneId) { userService.unbindPhone(userId, phoneId); }
    @Override public UserEmailDto bindEmail(String userId, BindEmailRequest req) { return userService.bindEmail(userId, req); }
    @Override public void unbindEmail(String userId, String emailId) { userService.unbindEmail(userId, emailId); }
    @Override public List<UserThirdPartyBindDto> listThirdPartyBinds(String userId) { return userService.listThirdPartyBinds(userId); }
    @Override public UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req) { return userService.bindThirdParty(userId, req); }
    @Override public void unbindThirdParty(String userId, String bindId) { userService.unbindThirdParty(userId, bindId); }
    @Override public List<UserTagDto> listTags(String userId) { return userService.listTags(userId); }
    @Override public void setTags(String userId, SetUserTagsRequest req) { userService.setTags(userId, req); }
    @Override public void deleteTag(String userId, String tagName) { userService.deleteTag(userId, tagName); }
    @Override public List<UserAccountDto> listAccounts(String userId) { return userService.listAccounts(userId); }
    @Override public UserDefaultAccountDto getDefaultAccount(String userId) { return userService.getDefaultAccount(userId); }
    @Override public UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req) { return userService.setDefaultAccount(userId, req); }
    @Override public void changeStatus(String userId, ChangeUserStatusRequest req) { userService.changeStatus(userId, req); }
    @Override public MergeUsersResponse merge(MergeUsersRequest req) { return userService.merge(req); }
    @Override public RealNameStatusDto getRealNameStatus(String userId) { return userService.getRealNameStatus(userId); }
}