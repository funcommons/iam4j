package fun.commons.iam4j.identity.client.impl;

import fun.commons.iam4j.identity.client.IamUserClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

/**
 * mode=remote 实现 — 经 HttpTransport 调到远程 iam4j-identity 服务。
 */
public class RemoteIamUserClient implements IamUserClient {

    private final String remoteUrl;
    private final HttpTransport http;

    public RemoteIamUserClient(String remoteUrl, HttpTransport http) {
        this.remoteUrl = remoteUrl;
        this.http = http;
    }

    @Override public UserDto create(CreateUserRequest req) {
        return http.post(remoteUrl + "/v1/users", req, UserDto.class);
    }
    @Override public UserDto getById(String id) {
        return http.get(remoteUrl + "/v1/users/" + id, UserDto.class);
    }
    @Override public Optional<UserResolveDto> resolveByPhone(String phone) {
        try {
            return Optional.ofNullable(http.get(remoteUrl + "/v1/users/resolve?phone=" + phone, UserResolveDto.class));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
    @Override public Optional<UserDto> findById(String id) {
        // 远端 10400 NOT_FOUND 视为 empty（HttpTransport 应转为 ApiException，此处兜底 catch）
        try {
            return Optional.ofNullable(http.get(remoteUrl + "/v1/users/" + id, UserDto.class));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
    @Override public UserDto update(String id, UpdateUserRequest req) {
        return http.post(remoteUrl + "/v1/users/" + id, req, UserDto.class);
    }
    @Override public UserPhoneDto bindPhone(String userId, BindPhoneRequest req) {
        return http.post(remoteUrl + "/v1/users/" + userId + "/phones", req, UserPhoneDto.class);
    }
    @Override public void unbindPhone(String userId, String phoneId) {
        http.get(remoteUrl + "/v1/users/" + userId + "/phones/" + phoneId + "/_delete_marker", Void.class);
    }
    @Override public UserEmailDto bindEmail(String userId, BindEmailRequest req) {
        return http.post(remoteUrl + "/v1/users/" + userId + "/emails", req, UserEmailDto.class);
    }
    @Override public void unbindEmail(String userId, String emailId) {
        http.get(remoteUrl + "/v1/users/" + userId + "/emails/" + emailId + "/_delete_marker", Void.class);
    }
    @Override public List<UserThirdPartyBindDto> listThirdPartyBinds(String userId) {
        UserThirdPartyBindDto[] arr = http.get(remoteUrl + "/v1/users/" + userId + "/third-party-binds", UserThirdPartyBindDto[].class);
        return arr == null ? Collections.emptyList() : Arrays.asList(arr);
    }
    @Override public UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req) {
        return http.post(remoteUrl + "/v1/users/" + userId + "/third-party-binds", req, UserThirdPartyBindDto.class);
    }
    @Override public void unbindThirdParty(String userId, String bindId) {
        http.get(remoteUrl + "/v1/users/" + userId + "/third-party-binds/" + bindId + "/_delete_marker", Void.class);
    }
    @Override public List<UserTagDto> listTags(String userId) {
        UserTagDto[] arr = http.get(remoteUrl + "/v1/users/" + userId + "/tags", UserTagDto[].class);
        return arr == null ? Collections.emptyList() : Arrays.asList(arr);
    }
    @Override public void setTags(String userId, SetUserTagsRequest req) {
        http.post(remoteUrl + "/v1/users/" + userId + "/tags", req, Void.class);
    }
    @Override public void deleteTag(String userId, String tagName) {
        http.get(remoteUrl + "/v1/users/" + userId + "/tags/" + tagName + "/_delete_marker", Void.class);
    }
    @Override public List<UserAccountDto> listAccounts(String userId) {
        UserAccountDto[] arr = http.get(remoteUrl + "/v1/users/" + userId + "/accounts", UserAccountDto[].class);
        return arr == null ? Collections.emptyList() : Arrays.asList(arr);
    }
    @Override public UserDefaultAccountDto getDefaultAccount(String userId) {
        return http.get(remoteUrl + "/v1/users/" + userId + "/default-account", UserDefaultAccountDto.class);
    }
    @Override public UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req) {
        return http.post(remoteUrl + "/v1/users/" + userId + "/default-account", req, UserDefaultAccountDto.class);
    }
    @Override public void changeStatus(String userId, ChangeUserStatusRequest req) {
        http.post(remoteUrl + "/v1/users/" + userId + "/status", req, Void.class);
    }
    @Override public MergeUsersResponse merge(MergeUsersRequest req) {
        return http.post(remoteUrl + "/v1/users/merge", req, MergeUsersResponse.class);
    }
    @Override public RealNameStatusDto getRealNameStatus(String userId) {
        return http.get(remoteUrl + "/v1/users/" + userId + "/real-name/status", RealNameStatusDto.class);
    }
}