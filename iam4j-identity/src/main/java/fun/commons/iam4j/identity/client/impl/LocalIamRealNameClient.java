package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamRealNameClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamRealNameService;

public class LocalIamRealNameClient implements IamRealNameClient {

    private final IamRealNameService service;

    public LocalIamRealNameClient(IamRealNameService service) {
        this.service = service;
    }

    @Override public RealNameStatusDto submitPersonalRealName(String userId, SubmitPersonalRealNameRequest req) { return service.submitPersonalRealName(userId, req); }
    @Override public UserRealNameDetailDto getPersonalRealName(String userId) { return service.getPersonalRealName(userId); }
    @Override public IPage<UserRealNameLogDto> listPersonalRealNameLogs(String userId, int page, int size) { return service.listPersonalRealNameLogs(userId, page, size); }
    @Override public AccountRealNameDto submitEnterpriseRealName(String accountId, SubmitEnterpriseRealNameRequest req) { return service.submitEnterpriseRealName(accountId, req); }
    @Override public AccountRealNameDto getEnterpriseRealName(String accountId, Integer version) { return service.getEnterpriseRealName(accountId, version); }
    @Override public IPage<AccountRealNameLogDto> listEnterpriseRealNameLogs(String accountId, Integer version, int page, int size) { return service.listEnterpriseRealNameLogs(accountId, version, page, size); }
    @Override public AccountRealNameChangeDto applyChange(String accountId, ApplyChangeRequest req, long operatorUserId) { return service.applyChange(accountId, req, operatorUserId); }
    @Override public IPage<AccountRealNameChangeDto> listChanges(String accountId, ChangeLogQuery q) { return service.listChanges(accountId, q); }
    @Override public AccountRealNameChangeDto getChange(String accountId, String changeId) { return service.getChange(accountId, changeId); }
    @Override public AccountRealNameChangeDto confirmChange(String accountId, String changeId, ConfirmChangeRequest req) { return service.confirmChange(accountId, changeId, req); }
    @Override public AccountRealNameChangeDto approveChange(String accountId, String changeId, ApproveChangeRequest req, long approverUserId) { return service.approveChange(accountId, changeId, req, approverUserId); }
    @Override public AccountRealNameChangeDto rejectChange(String accountId, String changeId, RejectChangeRequest req, long approverUserId) { return service.rejectChange(accountId, changeId, req, approverUserId); }
}
