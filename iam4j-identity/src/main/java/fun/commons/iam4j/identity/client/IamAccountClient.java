package fun.commons.iam4j.identity.client;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.dto.*;

import java.util.List;

/**
 * 账户域客户端 — ACCT-001~012（12 API）。
 * <p>业务方可实现 {@code @Primary} 覆盖默认。
 */
public interface IamAccountClient {

    AccountAdminDto create(CreateAccountRequest req);

    AccountAdminDto getById(String accountId);

    AccountAdminDto update(String accountId, UpdateAccountRequest req);

    AccountAdminDto upgradeToEnterprise(String accountId, UpgradeToEnterpriseRequest req, long operatorUserId);

    AccountAdminDto changeStatus(String accountId, ChangeAccountStatusRequest req);

    IPage<AccountChangeLogDto> listChangeLogs(String accountId, AccountChangeLogQuery q);

    List<AccountAddressDto> listAddresses(String accountId);

    AccountAddressDto addAddress(String accountId, CreateAddressRequest req);

    AccountAddressDto updateAddress(String accountId, String addressId, UpdateAddressRequest req);

    void deleteAddress(String accountId, String addressId);

    List<AccountTagDto> listTags(String accountId);

    List<Integer> setTags(String accountId, SetAccountTagsRequest req);
}
