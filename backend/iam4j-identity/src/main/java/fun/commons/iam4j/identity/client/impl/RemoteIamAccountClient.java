package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamAccountClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

import java.util.List;

/**
 * mode=remote 实现 — 经 HttpTransport 调远程 iam4j-identity。
 *
 * <p>TODO: paged 返回与 HttpTransport+Jackson 不兼容（泛型接口反序列化限制），同 PLATFORM batch。
 * 涉及 listChangeLogs 方法 — 暂 throw UnsupportedOperationException。
 */
public class RemoteIamAccountClient implements IamAccountClient {

    private final String remoteUrl;
    private final HttpTransport http;

    public RemoteIamAccountClient(String remoteUrl, HttpTransport http) {
        this.remoteUrl = remoteUrl;
        this.http = http;
    }

    private static UnsupportedOperationException notSupportedYet(String op) {
        return new UnsupportedOperationException(
                "RemoteIamAccountClient." + op + " requires typed page HttpTransport support — TODO");
    }

    @Override public AccountAdminDto create(CreateAccountRequest req) {
        return http.post(remoteUrl + "/v1/accounts", req, AccountAdminDto.class);
    }
    @Override public AccountAdminDto getById(String accountId) {
        return http.get(remoteUrl + "/v1/accounts/" + accountId, AccountAdminDto.class);
    }
    @Override public AccountAdminDto update(String accountId, UpdateAccountRequest req) {
        return http.patch(remoteUrl + "/v1/accounts/" + accountId, req, AccountAdminDto.class);
    }
    @Override public AccountAdminDto upgradeToEnterprise(String accountId, UpgradeToEnterpriseRequest req) {
        return http.post(remoteUrl + "/v1/accounts/" + accountId + "/upgrade-to-enterprise", req, AccountAdminDto.class);
    }
    @Override public AccountAdminDto changeStatus(String accountId, ChangeAccountStatusRequest req) {
        return http.patch(remoteUrl + "/v1/accounts/" + accountId + "/status", req, AccountAdminDto.class);
    }
    @Override public IPage<AccountChangeLogDto> listChangeLogs(String accountId, AccountChangeLogQuery q) {
        String url = remoteUrl + "/v1/accounts/" + accountId + "/change-logs?page=" + q.page() + "&size=" + q.size();
        if (q.changeType() != null) url += "&changeType=" + q.changeType();
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<AccountChangeLogDto>>>() {})
                .getData();
    }

    @Override public List<AccountAddressDto> listAddresses(String accountId) {
        return http.get(remoteUrl + "/v1/accounts/" + accountId + "/addresses", (Class<List<AccountAddressDto>>) (Class<?>) List.class);
    }
    @Override public AccountAddressDto addAddress(String accountId, CreateAddressRequest req) {
        return http.post(remoteUrl + "/v1/accounts/" + accountId + "/addresses", req, AccountAddressDto.class);
    }
    @Override public AccountAddressDto updateAddress(String accountId, String addressId, UpdateAddressRequest req) {
        return http.patch(remoteUrl + "/v1/accounts/" + accountId + "/addresses/" + addressId, req, AccountAddressDto.class);
    }
    @Override public void deleteAddress(String accountId, String addressId) {
        http.get(remoteUrl + "/v1/accounts/" + accountId + "/addresses/" + addressId + "/_delete_marker", Void.class);
    }
    @Override public List<AccountTagDto> listTags(String accountId) {
        return http.get(remoteUrl + "/v1/accounts/" + accountId + "/tags", (Class<List<AccountTagDto>>) (Class<?>) List.class);
    }
    @Override public List<Integer> setTags(String accountId, SetAccountTagsRequest req) {
        return http.patch(remoteUrl + "/v1/accounts/" + accountId + "/tags", req, (Class<List<Integer>>) (Class<?>) List.class);
    }
}
