package fun.commons.iam4j.identity.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.util.List;

/**
 * 账户域服务 — ACCT-001~012（12 API）。
 *
 * <p>约束：
 * <ul>
 *   <li>PERSONAL 类型账户由 USER-001 自动创建（1:1 with user），ACCT-001 仅接受 ENTERPRISE</li>
 *   <li>ACCT-004 upgrade-to-enterprise 要求操作人个人实名 + 当前账户为 PERSONAL/ACTIVE</li>
 *   <li>ACCT-008/009 默认地址切换依赖 partial unique uk_address_default 兜底</li>
 *   <li>所有写操作通过 iami_account_change_log 审计</li>
 * </ul>
 */
public interface IamAccountService {

    /** ACCT-001 创建 ENTERPRISE 账户（PERSONAL 由 USER-001 自动建） */
    AccountAdminDto create(CreateAccountRequest req);

    /** ACCT-002 查账户（admin view 含 enterprise_attr + member_count + real_name_status） */
    AccountAdminDto getById(String accountId);

    /** ACCT-003 更新账户（部分字段） */
    AccountAdminDto update(String accountId, UpdateAccountRequest req);

    /** ACCT-004 PERSONAL → ENTERPRISE 升级 — 操作者从 {@code OperatorContext.currentUserId()} 读取 */
    AccountAdminDto upgradeToEnterprise(String accountId, UpgradeToEnterpriseRequest req);

    /** ACCT-005 改账户状态 */
    AccountAdminDto changeStatus(String accountId, ChangeAccountStatusRequest req);

    /** ACCT-006 变更记录分页 */
    IPage<AccountChangeLogDto> listChangeLogs(String accountId, AccountChangeLogQuery q);

    // ================ 地址子资源 ================

    /** ACCT-007 列地址 */
    List<AccountAddressDto> listAddresses(String accountId);

    /** ACCT-008 新增地址 */
    AccountAddressDto addAddress(String accountId, CreateAddressRequest req);

    /** ACCT-009 更新地址 */
    AccountAddressDto updateAddress(String accountId, String addressId, UpdateAddressRequest req);

    /** ACCT-010 软删地址 */
    void deleteAddress(String accountId, String addressId);

    // ================ 标签子资源 ================

    /** ACCT-011 列标签 */
    List<AccountTagDto> listTags(String accountId);

    /** ACCT-012 全量替换标签 */
    List<Integer> setTags(String accountId, SetAccountTagsRequest req);
}
