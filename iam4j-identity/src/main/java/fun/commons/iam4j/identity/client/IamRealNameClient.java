package fun.commons.iam4j.identity.client;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

/** 实名域客户端 — REAL-001~012 */
public interface IamRealNameClient {

    RealNameStatusDto submitPersonalRealName(String userId, SubmitPersonalRealNameRequest req);

    UserRealNameDetailDto getPersonalRealName(String userId);

    IPage<UserRealNameLogDto> listPersonalRealNameLogs(String userId, int page, int size);

    AccountRealNameDto submitEnterpriseRealName(String accountId, SubmitEnterpriseRealNameRequest req);

    AccountRealNameDto getEnterpriseRealName(String accountId, Integer version);

    IPage<AccountRealNameLogDto> listEnterpriseRealNameLogs(String accountId, Integer version, int page, int size);

    AccountRealNameChangeDto applyChange(String accountId, ApplyChangeRequest req, long operatorUserId);

    IPage<AccountRealNameChangeDto> listChanges(String accountId, ChangeLogQuery q);

    AccountRealNameChangeDto getChange(String accountId, String changeId);

    AccountRealNameChangeDto confirmChange(String accountId, String changeId, ConfirmChangeRequest req);

    AccountRealNameChangeDto approveChange(String accountId, String changeId, ApproveChangeRequest req, long approverUserId);

    AccountRealNameChangeDto rejectChange(String accountId, String changeId, RejectChangeRequest req, long approverUserId);
}
