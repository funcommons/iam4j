package fun.commons.iam4j.identity.service;

import fun.commons.iam4j.identity.dto.*;

import java.util.List;
import java.util.Optional;

/**
 * 用户域业务接口 — 17 个 API 的内部实现入口（mode=local 时由 LocalIamUserClient 包装）。
 *
 * <p>对应 [iam4j-identity接口设计.md] §3.1 用户域全部 17 个 API。
 */
public interface IamUserService {

    /** USER-001 — 创建用户（自动创建个人号 + 写 phone） */
    UserDto create(CreateUserRequest req);

    /** USER-002 — 查询用户（含 phoneMasked/email/realNameVerified）。不存在抛 IamBizException(NOT_FOUND)。 */
    UserDto getById(String id);

    /**
     * 编程式查询 — 不存在返回 Optional.empty()，不抛异常。
     *
     * <p>业务方调 {@code getById} 抛异常会触发 framework4j 的 GlobalExceptionHandler 产生 10400 响应，
     * 但当业务方想自己处理 "用户不存在" 的分支时（如 sample-app 的 getOrCreate 模式），
     * 用 {@code findById} 避免 try/catch 异常控制流。
     */
    Optional<UserDto> findById(String id);

    /** USER-003 — 更新用户基本信息 */
    UserDto update(String id, UpdateUserRequest req);

    /** USER-004 — 绑定手机 */
    UserPhoneDto bindPhone(String userId, BindPhoneRequest req);

    /** USER-005 — 解绑手机 */
    void unbindPhone(String userId, String phoneId);

    /** USER-006 — 绑定邮箱 */
    UserEmailDto bindEmail(String userId, BindEmailRequest req);

    /** USER-007 — 解绑邮箱 */
    void unbindEmail(String userId, String emailId);

    /** USER-008 — 查询三方绑定 */
    List<UserThirdPartyBindDto> listThirdPartyBinds(String userId);

    /** USER-009 — 绑定三方平台 */
    UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req);

    /** USER-010 — 解绑三方 */
    void unbindThirdParty(String userId, String bindId);

    /** USER-011 — 查询标签 */
    List<UserTagDto> listTags(String userId);

    /** USER-012 — 设置标签（全量替换） */
    void setTags(String userId, SetUserTagsRequest req);

    /** USER-013 — 删除标签 */
    void deleteTag(String userId, String tagName);

    /** USER-014 — 查询可用账户列表（来自 iami_membership ACTIVE） */
    List<UserAccountDto> listAccounts(String userId);

    /** USER-015 — 查询默认账户 */
    UserDefaultAccountDto getDefaultAccount(String userId);

    /** USER-016 — 设置默认账户 */
    UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req);

    /** USER-017 — 冻结/解冻/注销 */
    void changeStatus(String userId, ChangeUserStatusRequest req);

    /** USER-018 — 用户合并 */
    MergeUsersResponse merge(MergeUsersRequest req);

    /** USER-019 — 实名状态查询 */
    RealNameStatusDto getRealNameStatus(String userId);

    /**
     * USER-020 — 手机号解析用户（邀请/绑定场景）。
     *
     * @return 用户最小视图（id/昵称/状态）；未注册或格式非法返回
     *         {@code Optional.empty()}，调用方据此引导"走创建/导入"分支。
     */
    Optional<UserResolveDto> resolveByPhone(String phone);
}