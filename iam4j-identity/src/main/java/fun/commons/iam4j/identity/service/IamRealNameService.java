package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

/**
 * 实名域服务 — REAL-001~012（12 API）。
 *
 * <p>REAL-001~003 操作个人实名（iami_user_real_name + _log）。
 * <p>REAL-004~012 操作企业实名（iami_account_real_name + _log + _change_log）。
 * <p>credit_no 在 DB 用 AES-256-GCM 加密（BYTEA），API 入参/出参用明文。
 */
public interface IamRealNameService {

    // ============ 个人实名（REAL-001~003） ============

    /** REAL-001 提交个人实名 */
    RealNameStatusDto submitPersonalRealName(String userId, SubmitPersonalRealNameRequest req);

    /** REAL-002 查询个人实名（明文 — 含敏感字段） */
    UserRealNameDetailDto getPersonalRealName(String userId);

    /** REAL-003 列表分页 */
    IPage<UserRealNameLogDto> listPersonalRealNameLogs(String userId, int page, int size);

    // ============ 企业实名（REAL-004~006） ============

    /** REAL-004 提交企业实名 */
    AccountRealNameDto submitEnterpriseRealName(String accountId, SubmitEnterpriseRealNameRequest req);

    /** REAL-005 查询企业实名 */
    AccountRealNameDto getEnterpriseRealName(String accountId, Integer version);

    /** REAL-006 列表分页 */
    IPage<AccountRealNameLogDto> listEnterpriseRealNameLogs(String accountId, Integer version, int page, int size);

    // ============ 变更申请（REAL-007~012） ============

    /** REAL-007 申请变更 */
    AccountRealNameChangeDto applyChange(String accountId, ApplyChangeRequest req, long operatorUserId);

    /** REAL-008 变更历史 */
    IPage<AccountRealNameChangeDto> listChanges(String accountId, ChangeLogQuery q);

    /** REAL-009 变更详情 */
    AccountRealNameChangeDto getChange(String accountId, String changeId);

    /** REAL-010 双验确认 */
    AccountRealNameChangeDto confirmChange(String accountId, String changeId, ConfirmChangeRequest req);

    /** REAL-011 审批通过 */
    AccountRealNameChangeDto approveChange(String accountId, String changeId, ApproveChangeRequest req, long approverUserId);

    /** REAL-012 拒绝 */
    AccountRealNameChangeDto rejectChange(String accountId, String changeId, RejectChangeRequest req, long approverUserId);
}
