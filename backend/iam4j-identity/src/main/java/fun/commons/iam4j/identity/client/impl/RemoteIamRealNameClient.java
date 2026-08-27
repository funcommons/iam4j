package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamRealNameClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.transport.HttpTransport;

/** mode=remote — 经 HttpTransport。paged 方法 throw UnsupportedOperationException（见 PLATFORM 注释） */
public class RemoteIamRealNameClient implements IamRealNameClient {

    private final String base;
    private final HttpTransport http;

    public RemoteIamRealNameClient(String remoteUrl, HttpTransport http) {
        this.base = remoteUrl;
        this.http = http;
    }

    private static UnsupportedOperationException notSupported(String op) {
        return new UnsupportedOperationException("RemoteIamRealNameClient." + op + " requires typed page HttpTransport — TODO");
    }

    @Override public RealNameStatusDto submitPersonalRealName(String userId, SubmitPersonalRealNameRequest req) {
        return http.post(base + "/v1/users/" + userId + "/real-name", req, RealNameStatusDto.class);
    }
    @Override public UserRealNameDetailDto getPersonalRealName(String userId) {
        return http.get(base + "/v1/users/" + userId + "/real-name", UserRealNameDetailDto.class);
    }
    @Override public IPage<UserRealNameLogDto> listPersonalRealNameLogs(String userId, int page, int size) {
        String url = base + "/v1/users/" + userId + "/real-name/logs?page=" + page + "&size=" + size;
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<UserRealNameLogDto>>>() {})
                .getData();
    }

    @Override public AccountRealNameDto submitEnterpriseRealName(String accountId, SubmitEnterpriseRealNameRequest req) {
        return http.post(base + "/v1/accounts/" + accountId + "/real-name", req, AccountRealNameDto.class);
    }
    @Override public AccountRealNameDto getEnterpriseRealName(String accountId, Integer version) {
        String url = base + "/v1/accounts/" + accountId + "/real-name" + (version == null ? "" : "?version=" + version);
        return http.get(url, AccountRealNameDto.class);
    }
    @Override public IPage<AccountRealNameLogDto> listEnterpriseRealNameLogs(String accountId, Integer version, int page, int size) {
        String url = base + "/v1/accounts/" + accountId + "/real-name/logs?page=" + page + "&size=" + size;
        if (version != null) url += "&version=" + version;
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<AccountRealNameLogDto>>>() {})
                .getData();
    }

    @Override public AccountRealNameChangeDto applyChange(String accountId, ApplyChangeRequest req) {
        return http.post(base + "/v1/accounts/" + accountId + "/real-name/changes", req, AccountRealNameChangeDto.class);
    }
    @Override public IPage<AccountRealNameChangeDto> listChanges(String accountId, ChangeLogQuery q) {
        String url = base + "/v1/accounts/" + accountId + "/real-name/changes?page=" + q.page() + "&size=" + q.size();
        if (q.changeType() != null) url += "&changeType=" + q.changeType();
        if (q.approvalStatus() != null) url += "&approvalStatus=" + q.approvalStatus();
        return http.getForType(url,
                new com.fasterxml.jackson.core.type.TypeReference<
                        fun.commons.framework4j.web.ApiResponse<com.baomidou.mybatisplus.extension.plugins.pagination.Page<AccountRealNameChangeDto>>>() {})
                .getData();
    }
    @Override public AccountRealNameChangeDto getChange(String accountId, String changeId) {
        return http.get(base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId, AccountRealNameChangeDto.class);
    }
    @Override public AccountRealNameChangeDto confirmChange(String accountId, String changeId, ConfirmChangeRequest req) {
        return http.post(base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId + "/confirm", req, AccountRealNameChangeDto.class);
    }
    @Override public AccountRealNameChangeDto approveChange(String accountId, String changeId, ApproveChangeRequest req, long approverUserId) {
        return http.post(base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId + "/approve", req, AccountRealNameChangeDto.class);
    }
    @Override public AccountRealNameChangeDto rejectChange(String accountId, String changeId, RejectChangeRequest req, long approverUserId) {
        return http.post(base + "/v1/accounts/" + accountId + "/real-name/changes/" + changeId + "/reject", req, AccountRealNameChangeDto.class);
    }
}
