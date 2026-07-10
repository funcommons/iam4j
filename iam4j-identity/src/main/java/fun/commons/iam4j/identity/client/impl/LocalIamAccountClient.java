package fun.commons.iam4j.identity.client.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import fun.commons.iam4j.identity.client.IamAccountClient;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.service.IamAccountService;

import java.util.List;

/** mode=local 实现 */
public class LocalIamAccountClient implements IamAccountClient {

    private final IamAccountService accountService;

    public LocalIamAccountClient(IamAccountService accountService) {
        this.accountService = accountService;
    }

    @Override public AccountAdminDto create(CreateAccountRequest req) { return accountService.create(req); }
    @Override public AccountAdminDto getById(String accountId) { return accountService.getById(accountId); }
    @Override public AccountAdminDto update(String accountId, UpdateAccountRequest req) { return accountService.update(accountId, req); }
    @Override public AccountAdminDto upgradeToEnterprise(String accountId, UpgradeToEnterpriseRequest req, long operatorUserId) {
        return accountService.upgradeToEnterprise(accountId, req, operatorUserId);
    }
    @Override public AccountAdminDto changeStatus(String accountId, ChangeAccountStatusRequest req) { return accountService.changeStatus(accountId, req); }
    @Override public IPage<AccountChangeLogDto> listChangeLogs(String accountId, AccountChangeLogQuery q) { return accountService.listChangeLogs(accountId, q); }
    @Override public List<AccountAddressDto> listAddresses(String accountId) { return accountService.listAddresses(accountId); }
    @Override public AccountAddressDto addAddress(String accountId, CreateAddressRequest req) { return accountService.addAddress(accountId, req); }
    @Override public AccountAddressDto updateAddress(String accountId, String addressId, UpdateAddressRequest req) { return accountService.updateAddress(accountId, addressId, req); }
    @Override public void deleteAddress(String accountId, String addressId) { accountService.deleteAddress(accountId, addressId); }
    @Override public List<AccountTagDto> listTags(String accountId) { return accountService.listTags(accountId); }
    @Override public List<Integer> setTags(String accountId, SetAccountTagsRequest req) { return accountService.setTags(accountId, req); }
}
