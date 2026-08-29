package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.IamUserService;
import fun.commons.iam4j.identity.service.impl.merge.MergeRunner;
import fun.commons.iam4j.identity.service.impl.merge.MergeStrategy;
import fun.commons.iam4j.identity.util.IdUtils;
import fun.commons.framework4j.sensitive.util.AesGcmCryptoUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.*;

/**
 * 用户域 17 API 业务实现 — 默认绑定 iami_user 5 张扩展表 + iami_account + iami_user_merge_log。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IamUserServiceImpl implements IamUserService {

    private final IamUserMapper userMapper;
    private final IamUserPhoneMapper phoneMapper;
    private final IamUserEmailMapper emailMapper;
    private final IamUserThirdPartyBindMapper bindMapper;
    private final IamUserRealNameMapper realNameMapper;
    private final IamUserTagMapper tagMapper;
    private final IamUserTagDictMapper tagDictMapper;
    private final IamAccountMapper accountMapper;
    private final IamPlatformMapper platformMapper;
    private final IamUserMergeLogMapper mergeLogMapper;
    /**
     * AES-256-GCM 密钥（32 字节），从 {@link KmsClient} 装载（默认 {@link fun.commons.iam4j.identity.kms.LocalKmsClient}）。
     * <p>生产环境请注入 KMS 实现（AWS KMS / Vault / 国产化），禁止使用 stub。
     */
    private final KmsClient kmsClient;

    // ============================================================
    // USER-001 创建用户
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserDto create(CreateUserRequest req) {
        String phoneHash = sha256Hex(req.phone());
        if (phoneMapper.countByPhoneHash(phoneHash) > 0) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "手机号");
        }

        long userId = IdUtils.nextId();
        long accountId = IdUtils.nextId();
        long phoneRowId = IdUtils.nextId();

        IamAccountDO account = new IamAccountDO();
        account.setId(accountId);
        account.setName(req.nickname());
        account.setType("PERSONAL");
        account.setStatus("ACTIVE");
        account.setAttributesJson(fun.commons.iam4j.identity.handler.JsonbTypeHandler.toJson(req.attributes()));
        accountMapper.insert(account);

        IamUserDO user = new IamUserDO();
        user.setId(userId);
        user.setNickname(req.nickname());
        user.setAvatarUrl(req.avatarUrl() == null ? "" : req.avatarUrl());
        user.setStatus("ACTIVE");
        user.setDefaultAccountId(accountId);
        user.setAttributesJson(fun.commons.iam4j.identity.handler.JsonbTypeHandler.toJson(req.attributes()));
        userMapper.insert(user);

        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(phoneRowId);
        phone.setUserId(userId);
        phone.setPhoneHash(phoneHash);
        phone.setPhoneEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), req.phone()).getBytes(StandardCharsets.UTF_8));
        phone.setIsPrimary(true);
        phoneMapper.insert(phone);

        emit("user.created", "user", String.valueOf(userId),
                java.util.Map.of("nickname", user.getNickname(), "status", "ACTIVE"));
        return toUserDto(user, phone, null, false);
    }

    // ============================================================
    // USER-002 查询用户
    // ============================================================
    @Override
    public UserDto getById(String id) {
        return findById(id)
                .orElseThrow(() -> new IamBizException(ErrorCode.NOT_FOUND, "用户"));
    }

    @Override
    public Optional<UserDto> findById(String id) {
        long uid = parseId(id);
        IamUserDO user = userMapper.selectById(uid);
        if (user == null) {
            return Optional.empty();
        }
        IamUserPhoneDO primaryPhone = phoneMapper.listByUserId(uid).stream()
                .filter(p -> Boolean.TRUE.equals(p.getIsPrimary()))
                .findFirst().orElse(null);
        IamUserEmailDO primaryEmail = emailMapper.listByUserId(uid).stream()
                .filter(e -> Boolean.TRUE.equals(e.getIsPrimary()))
                .findFirst().orElse(null);
        boolean verified = realNameMapper.selectById(uid) != null;
        return Optional.of(toUserDto(user, primaryPhone, primaryEmail, verified));
    }

    // ============================================================
    // USER-003 更新用户基本信息
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserDto update(String id, UpdateUserRequest req) {
        long uid = parseId(id);
        IamUserDO user = mustGetUser(uid);

        if (req.nickname() != null && !req.nickname().isBlank()) {
            user.setNickname(req.nickname());
        }
        if (req.avatarUrl() != null) {
            user.setAvatarUrl(req.avatarUrl());
        }
        if (req.attributes() != null) {
            user.setAttributesJson(fun.commons.iam4j.identity.handler.JsonbTypeHandler.toJson(req.attributes()));
        }
        userMapper.updateById(user);
        emit("user.updated", "user", String.valueOf(uid), java.util.Map.of("nickname", user.getNickname()));
        return getById(id);
    }

    // ============================================================
    // USER-004 绑定手机
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserPhoneDto bindPhone(String userId, BindPhoneRequest req) {
        long uid = parseId(userId);
        mustGetUser(uid);

        String hash = sha256Hex(req.phone());
        if (phoneMapper.countByPhoneHash(hash) > 0) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "手机号");
        }

        boolean primary = Boolean.TRUE.equals(req.isPrimary());
        if (primary) {
            clearPrimaryPhone(uid);
        }

        long phoneId = IdUtils.nextId();
        IamUserPhoneDO phone = new IamUserPhoneDO();
        phone.setId(phoneId);
        phone.setUserId(uid);
        phone.setPhoneHash(hash);
        phone.setPhoneEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), req.phone()).getBytes(StandardCharsets.UTF_8));
        phone.setIsPrimary(primary);
        phoneMapper.insert(phone);

        return toPhoneDto(phone);
    }

    // ============================================================
    // USER-005 解绑手机
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void unbindPhone(String userId, String phoneId) {
        long uid = parseId(userId);
        IamUserPhoneDO phone = phoneMapper.selectActiveById(parseId(phoneId));
        if (phone == null || !phone.getUserId().equals(uid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "手机绑定");
        }
        phoneMapper.deleteById(phone.getId());
    }

    // ============================================================
    // USER-006 绑定邮箱
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserEmailDto bindEmail(String userId, BindEmailRequest req) {
        long uid = parseId(userId);
        mustGetUser(uid);

        long existing = emailMapper.selectCount(new LambdaQueryWrapper<IamUserEmailDO>()
                .eq(IamUserEmailDO::getEmail, req.email())
                .eq(IamUserEmailDO::getIsDeleted, false));
        if (existing > 0) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "邮箱");
        }

        boolean primary = Boolean.TRUE.equals(req.isPrimary());
        if (primary) {
            clearPrimaryEmail(uid);
        }

        long emailId = IdUtils.nextId();
        IamUserEmailDO email = new IamUserEmailDO();
        email.setId(emailId);
        email.setUserId(uid);
        email.setEmail(req.email());
        email.setIsPrimary(primary);
        emailMapper.insert(email);

        return toEmailDto(email);
    }

    // ============================================================
    // USER-007 解绑邮箱
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void unbindEmail(String userId, String emailId) {
        long uid = parseId(userId);
        IamUserEmailDO email = emailMapper.selectActiveById(parseId(emailId));
        if (email == null || !email.getUserId().equals(uid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "邮箱绑定");
        }
        emailMapper.deleteById(email.getId());
    }

    // ============================================================
    // USER-008 查询三方绑定
    // ============================================================
    @Override
    public List<UserThirdPartyBindDto> listThirdPartyBinds(String userId) {
        long uid = parseId(userId);
        mustGetUser(uid);
        return bindMapper.listByUserId(uid).stream()
                .map(this::toBindDto)
                .toList();
    }

    // ============================================================
    // USER-009 绑定三方平台
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserThirdPartyBindDto bindThirdParty(String userId, BindThirdPartyRequest req) {
        long uid = parseId(userId);
        mustGetUser(uid);

        IamPlatformDO platform = platformMapper.selectActiveByType(req.platformType());
        if (platform == null) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "该平台已下架");
        }
        long current = bindMapper.countByUserAndPlatform(uid, platform.getId());
        if (current >= platform.getBindCountLimit()) {
            throw new IamBizException(ErrorCode.OVER_BIND_LIMIT, platform.getPlatformName());
        }

        long bindId = IdUtils.nextId();
        IamUserThirdPartyBindDO bind = new IamUserThirdPartyBindDO();
        bind.setId(bindId);
        bind.setUserId(uid);
        bind.setPlatformId(platform.getId());
        bind.setThirdPartyUid(req.thirdPartyUid());
        bind.setThirdPartyUnionid(req.thirdPartyUnionid() == null ? "" : req.thirdPartyUnionid());
        bind.setNickname(req.nickname() == null ? "" : req.nickname());
        bind.setAvatarUrl(req.avatarUrl() == null ? "" : req.avatarUrl());
        bind.setExtraJson(fun.commons.iam4j.identity.handler.JsonbTypeHandler.toJson(req.extra()));
        bind.setBoundAt(OffsetDateTime.now());
        bindMapper.insert(bind);

        return toBindDto(bind);
    }

    // ============================================================
    // USER-010 解绑三方
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void unbindThirdParty(String userId, String bindId) {
        long uid = parseId(userId);
        long bid = parseId(bindId);
        IamUserThirdPartyBindDO bind = bindMapper.selectById(bid);
        if (bind == null || !bind.getUserId().equals(uid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "三方绑定");
        }
        bindMapper.deleteById(bid);
    }

    // ============================================================
    // USER-011 查询标签
    // ============================================================
    @Override
    public List<UserTagDto> listTags(String userId) {
        long uid = parseId(userId);
        mustGetUser(uid);
        return tagMapper.listWithDictByUserId(uid).stream()
                .map(t -> new UserTagDto(
                        t.getTagId(),
                        String.valueOf(t.getUserId()),
                        t.getCategory(),
                        t.getTagValue(),
                        t.getLabel(),
                        t.getSortOrder()
                ))
                .toList();
    }

    // ============================================================
    // USER-012 设置标签（全量替换）
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void setTags(String userId, SetUserTagsRequest req) {
        long uid = parseId(userId);
        mustGetUser(uid);

        tagMapper.deleteAllByUserId(uid);
        for (SetUserTagsRequest.Item item : req.tags()) {
            IamUserTagDictDO dict = tagDictMapper.selectOne(new LambdaQueryWrapper<IamUserTagDictDO>()
                    .eq(IamUserTagDictDO::getCategory, item.category())
                    .eq(IamUserTagDictDO::getTagValue, item.value()));
            if (dict == null) {
                dict = new IamUserTagDictDO();
                dict.setCategory(item.category());
                dict.setTagValue(item.value());
                dict.setLabel(item.value());
                dict.setSortOrder(0);
                tagDictMapper.insert(dict);
            }
            IamUserTagDO tag = new IamUserTagDO();
            tag.setUserId(uid);
            tag.setTagId(dict.getId());
            tagMapper.insert(tag);
        }
    }

    // ============================================================
    // USER-013 删除标签（按 tag_name = "category:value"）
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void deleteTag(String userId, String tagName) {
        long uid = parseId(userId);
        int idx = tagName.indexOf(':');
        if (idx <= 0 || idx == tagName.length() - 1) {
            throw new IamBizException(ErrorCode.FORMAT_INVALID, "标签");
        }
        String category = tagName.substring(0, idx);
        String value = tagName.substring(idx + 1);

        IamUserTagDictDO dict = tagDictMapper.selectOne(new LambdaQueryWrapper<IamUserTagDictDO>()
                .eq(IamUserTagDictDO::getCategory, category)
                .eq(IamUserTagDictDO::getTagValue, value));
        if (dict == null) return;

        tagMapper.delete(new LambdaQueryWrapper<IamUserTagDO>()
                .eq(IamUserTagDO::getUserId, uid)
                .eq(IamUserTagDO::getTagId, dict.getId()));
    }

    // ============================================================
    // USER-014 查询可用账户列表
    // ============================================================
    @Override
    public List<UserAccountDto> listAccounts(String userId) {
        long uid = parseId(userId);
        IamUserDO user = mustGetUser(uid);

        List<IamAccountDO> accounts = accountMapper.listActiveByUserId(uid);
        List<UserAccountDto> out = new ArrayList<>(accounts.size() + 1);
        if (user.getDefaultAccountId() != null && user.getDefaultAccountId() > 0) {
            accountMapper.selectActiveById(user.getDefaultAccountId());
        }
        for (IamAccountDO a : accounts) {
            boolean isDefault = a.getId().equals(user.getDefaultAccountId());
            out.add(new UserAccountDto(
                    String.valueOf(a.getId()),
                    a.getType(),
                    a.getName(),
                    a.getStatus(),
                    isDefault,
                    null,
                    "member"
            ));
        }
        return out;
    }

    // ============================================================
    // USER-015 查询默认账户
    // ============================================================
    @Override
    public UserDefaultAccountDto getDefaultAccount(String userId) {
        long uid = parseId(userId);
        IamUserDO user = mustGetUser(uid);
        if (user.getDefaultAccountId() == null || user.getDefaultAccountId() == 0) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "默认账户");
        }
        IamAccountDO account = accountMapper.selectActiveById(user.getDefaultAccountId());
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "默认账户");
        }
        return new UserDefaultAccountDto(
                String.valueOf(uid),
                String.valueOf(account.getId()),
                account.getType(),
                account.getName(),
                account.getStatus()
        );
    }

    // ============================================================
    // USER-016 设置默认账户
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public UserDefaultAccountDto setDefaultAccount(String userId, SetDefaultAccountRequest req) {
        long uid = parseId(userId);
        IamUserDO user = mustGetUser(uid);
        long accountId = parseId(req.accountId());
        IamAccountDO account = accountMapper.selectActiveById(accountId);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        user.setDefaultAccountId(accountId);
        userMapper.updateById(user);
        return new UserDefaultAccountDto(
                String.valueOf(uid),
                String.valueOf(account.getId()),
                account.getType(),
                account.getName(),
                account.getStatus()
        );
    }

    // ============================================================
    // USER-017 冻结/解冻/注销
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public void changeStatus(String userId, ChangeUserStatusRequest req) {
        long uid = parseId(userId);
        IamUserDO user = mustGetUser(uid);
        user.setStatus(switch (req.action()) {
            case "FREEZE" -> "FROZEN";
            case "UNFREEZE" -> "ACTIVE";
            case "CANCEL" -> "CANCELLED";
            default -> throw new IamBizException(ErrorCode.FORMAT_INVALID, "action");
        });
        userMapper.updateById(user);
        emit("user.status_changed", "user", String.valueOf(uid), java.util.Map.of("status", user.getStatus()));
    }

    // ============================================================
    // USER-018 用户合并
    // ============================================================
    @Override
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public MergeUsersResponse merge(MergeUsersRequest req) {
        long sourceId = parseId(req.sourceUserId());
        long targetId = parseId(req.targetUserId());
        if (sourceId == targetId) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "不能合并同一用户");
        }
        IamUserDO source = mustGetUser(sourceId);
        IamUserDO target = mustGetUser(targetId);
        if ("CANCELLED".equals(source.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "被合并用户已注销");
        }

        String strategy = req.conflictStrategy() == null ? "SKIP" : req.conflictStrategy();
        List<Map<String, Object>> skipped = new ArrayList<>();
        MergeRunner<IamUserPhoneDO> phoneRunner = new MergeRunner<>();
        MergeRunner.Result phoneR = phoneRunner.run(new MergeStrategy<>() {
            @Override public List<IamUserPhoneDO> listSource(long s) { return phoneMapper.listByUserId(s); }
            @Override public boolean hasConflict(long t, IamUserPhoneDO r) {
                return phoneMapper.selectCount(new LambdaQueryWrapper<IamUserPhoneDO>()
                        .eq(IamUserPhoneDO::getUserId, t)
                        .eq(IamUserPhoneDO::getPhoneHash, r.getPhoneHash())
                        .eq(IamUserPhoneDO::getIsDeleted, false)) > 0;
            }
            @Override public boolean handleConflict(long t, IamUserPhoneDO r, String st, List<Map<String, Object>> sk) {
                if ("OVERWRITE".equals(st)) {
                    phoneMapper.delete(new LambdaQueryWrapper<IamUserPhoneDO>()
                            .eq(IamUserPhoneDO::getUserId, t)
                            .eq(IamUserPhoneDO::getPhoneHash, r.getPhoneHash()));
                    return true;
                }
                return MergeRunner.skipWith(sk, "PHONE", Map.of("phone_hash", r.getPhoneHash()), "目标用户已绑定该手机");
            }
            @Override public void migrate(long t, IamUserPhoneDO r) {
                // P0-1 修复：uk_phone_hash_active 要求 phone_hash 全局唯一（is_deleted=false）
                // migrate 前先软删 source 行，避免插 target 时与 source 残留行冲突
                phoneMapper.deleteById(r.getId());
                r.setUserId(t); r.setId(IdUtils.nextId()); r.setIsPrimary(false);
                phoneMapper.insert(r);
            }
            @Override public void deleteSource(long s) {
                phoneMapper.delete(new LambdaQueryWrapper<IamUserPhoneDO>().eq(IamUserPhoneDO::getUserId, s));
            }
            @Override public String conflictType() { return "PHONE"; }
            @Override public Map<String, Object> conflictDescriptor(IamUserPhoneDO r) { return Map.of("phone_hash", r.getPhoneHash()); }
        }, sourceId, targetId, strategy);
        int movedPhones = phoneR.moved();
        skipped.addAll(phoneR.skipped());

        MergeRunner<IamUserEmailDO> emailRunner = new MergeRunner<>();
        MergeRunner.Result emailR = emailRunner.run(new MergeStrategy<>() {
            @Override public List<IamUserEmailDO> listSource(long s) { return emailMapper.listByUserId(s); }
            @Override public boolean hasConflict(long t, IamUserEmailDO r) {
                return emailMapper.selectCount(new LambdaQueryWrapper<IamUserEmailDO>()
                        .eq(IamUserEmailDO::getUserId, t)
                        .eq(IamUserEmailDO::getEmail, r.getEmail())
                        .eq(IamUserEmailDO::getIsDeleted, false)) > 0;
            }
            @Override public boolean handleConflict(long t, IamUserEmailDO r, String st, List<Map<String, Object>> sk) {
                return MergeRunner.skipWith(sk, "EMAIL", Map.of("email", r.getEmail()), "目标用户已绑定该邮箱");
            }
            @Override public void migrate(long t, IamUserEmailDO r) {
                // P0-1 修复：uk_email_active 要求 email 全局唯一（is_deleted=false）
                emailMapper.deleteById(r.getId());
                r.setUserId(t); r.setId(IdUtils.nextId()); r.setIsPrimary(false);
                emailMapper.insert(r);
            }
            @Override public void deleteSource(long s) {
                emailMapper.delete(new LambdaQueryWrapper<IamUserEmailDO>().eq(IamUserEmailDO::getUserId, s));
            }
            @Override public String conflictType() { return "EMAIL"; }
            @Override public Map<String, Object> conflictDescriptor(IamUserEmailDO r) { return Map.of("email", r.getEmail()); }
        }, sourceId, targetId, strategy);
        int movedEmails = emailR.moved();
        skipped.addAll(emailR.skipped());

        MergeRunner<IamUserThirdPartyBindDO> bindRunner = new MergeRunner<>();
        MergeRunner.Result bindR = bindRunner.run(new MergeStrategy<>() {
            @Override public List<IamUserThirdPartyBindDO> listSource(long s) { return bindMapper.listByUserId(s); }
            @Override public boolean hasConflict(long t, IamUserThirdPartyBindDO r) {
                return bindMapper.selectCount(new LambdaQueryWrapper<IamUserThirdPartyBindDO>()
                        .eq(IamUserThirdPartyBindDO::getUserId, t)
                        .eq(IamUserThirdPartyBindDO::getPlatformId, r.getPlatformId())
                        .eq(IamUserThirdPartyBindDO::getThirdPartyUid, r.getThirdPartyUid())
                        .eq(IamUserThirdPartyBindDO::getIsDeleted, false)) > 0;
            }
            @Override public boolean handleConflict(long t, IamUserThirdPartyBindDO r, String st, List<Map<String, Object>> sk) {
                return MergeRunner.skipWith(sk, "THIRD_PARTY_BIND",
                        Map.of("platform_id", r.getPlatformId()), "目标用户已绑定该平台 uid");
            }
            @Override public void migrate(long t, IamUserThirdPartyBindDO r) {
                r.setUserId(t); r.setId(IdUtils.nextId());
                bindMapper.insert(r);
            }
            @Override public void deleteSource(long s) {
                bindMapper.delete(new LambdaQueryWrapper<IamUserThirdPartyBindDO>().eq(IamUserThirdPartyBindDO::getUserId, s));
            }
            @Override public String conflictType() { return "THIRD_PARTY_BIND"; }
            @Override public Map<String, Object> conflictDescriptor(IamUserThirdPartyBindDO r) {
                return Map.of("platform_id", r.getPlatformId());
            }
        }, sourceId, targetId, strategy);
        int movedBinds = bindR.moved();
        skipped.addAll(bindR.skipped());

        // tags: tag_id 冲突直接跳过（不进 skipped 列表，保持原行为）
        for (IamUserTagMapper.IamUserTagWithDict t : tagMapper.listWithDictByUserId(sourceId)) {
            long dup = tagMapper.selectCount(new LambdaQueryWrapper<IamUserTagDO>()
                    .eq(IamUserTagDO::getUserId, targetId)
                    .eq(IamUserTagDO::getTagId, t.getTagId()));
            if (dup > 0) continue;
            IamUserTagDO nt = new IamUserTagDO();
            nt.setUserId(targetId);
            nt.setTagId(t.getTagId());
            tagMapper.insert(nt);
        }
        tagMapper.deleteAllByUserId(sourceId);

        // 5. source 软删
        source.setStatus("CANCELLED");
        userMapper.updateById(source);

        // 6. 落审计
        IamUserMergeLogDO log = new IamUserMergeLogDO();
        log.setSourceUserId(sourceId);
        log.setTargetUserId(targetId);
        log.setConflictStrategy(strategy);
        log.setMergedPhones(movedPhones);
        log.setMergedEmails(movedEmails);
        log.setMergedBinds(movedBinds);
        log.setMergedMemberships(0);
        log.setSkippedConflicts(fun.commons.iam4j.identity.handler.JsonbTypeHandler.toJsonList(skipped));
        log.setReason(req.reason() == null ? "" : req.reason());
        log.setOperatorId(0L);
        mergeLogMapper.insert(log);

        return new MergeUsersResponse(
                String.valueOf(targetId),
                String.valueOf(sourceId),
                new MergeUsersResponse.MergedItems(movedPhones, movedEmails, movedBinds, 0),
                skipped,
                "CANCELLED",
                System.currentTimeMillis()
        );
    }

    // ============================================================
    // USER-019 实名状态查询
    // ============================================================
    @Override
    public RealNameStatusDto getRealNameStatus(String userId) {
        long uid = parseId(userId);
        mustGetUser(uid);
        IamUserRealNameDO rn = realNameMapper.selectById(uid);
        if (rn == null) {
            return new RealNameStatusDto(String.valueOf(uid), false, null, null);
        }
        return new RealNameStatusDto(
                String.valueOf(uid),
                true,
                rn.getVerifiedAt() == null ? null : rn.getVerifiedAt().toInstant().toEpochMilli(),
                rn.getIdType()
        );
    }

    // ============================================================
    // USER-020 手机号解析用户（邀请场景）
    // ============================================================
    private static final java.util.regex.Pattern PHONE_RE = java.util.regex.Pattern.compile("^1[3-9]\\d{9}$");

    @Override
    public java.util.Optional<UserResolveDto> resolveByPhone(String phone) {
        if (phone == null || !PHONE_RE.matcher(phone).matches()) {
            return java.util.Optional.empty();
        }
        IamUserPhoneDO phoneRow = phoneMapper.selectByPhoneHash(sha256Hex(phone));
        if (phoneRow == null) {
            return java.util.Optional.empty();
        }
        IamUserDO user = userMapper.selectById(phoneRow.getUserId());
        if (user == null) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new UserResolveDto(
                String.valueOf(user.getId()), user.getNickname(), user.getStatus()));
    }

    // P1-1 事件外发埋点（outbox disabled / 单测未装配时为 null → no-op）
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private transient fun.commons.iam4j.identity.service.IamOutboxService outbox;

    private void emit(String eventType, String aggregateType, String aggregateId, java.util.Map<String, Object> data) {
        if (outbox != null) outbox.record(eventType, aggregateType, aggregateId, data);
    }

    // ============================================================
    // helpers
    // ============================================================
    private IamUserDO mustGetUser(long uid) {
        IamUserDO u = userMapper.selectById(uid);
        if (u == null) throw new IamBizException(ErrorCode.NOT_FOUND, "用户");
        return u;
    }

    private void clearPrimaryPhone(long uid) {
        for (IamUserPhoneDO p : phoneMapper.listByUserId(uid)) {
            if (Boolean.TRUE.equals(p.getIsPrimary())) {
                p.setIsPrimary(false);
                phoneMapper.updateById(p);
            }
        }
    }

    private void clearPrimaryEmail(long uid) {
        for (IamUserEmailDO e : emailMapper.listByUserId(uid)) {
            if (Boolean.TRUE.equals(e.getIsPrimary())) {
                e.setIsPrimary(false);
                emailMapper.updateById(e);
            }
        }
    }

    private static long parseId(String id) {
        if (id == null || id.isBlank()) {
            throw new IamBizException(ErrorCode.FORMAT_INVALID, "id");
        }
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            throw new IamBizException(ErrorCode.FORMAT_INVALID, "id");
        }
    }

    /**
     * SHA-256 → 16 进制字符串（64 字符）。
     * <p>用于 phone_hash / id_no_hash（DB CHAR(64) 列）。
     * <p>framework4j-sensitive 提供 {@code AesGcmCryptoUtil.deriveKey()}（SHA-256 → 32 字节），
     * 但不暴露 hex 输出，所以这里 inline JDK。
     */
    private static String sha256Hex(String input) {
        if (input == null) return null;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private UserDto toUserDto(IamUserDO user, IamUserPhoneDO phone, IamUserEmailDO email, Boolean verified) {
        String phonePlain = phone == null || phone.getPhoneEncrypted() == null ? null
                : AesGcmCryptoUtil.decrypt(kmsClient.getAesKey(), new String(phone.getPhoneEncrypted(), StandardCharsets.UTF_8));
        return new UserDto(
                String.valueOf(user.getId()),
                user.getNickname(),
                user.getAvatarUrl(),
                user.getStatus(),
                user.getDefaultAccountId() == null ? null : String.valueOf(user.getDefaultAccountId()),
                phonePlain,
                email == null ? null : email.getEmail(),
                verified,
                fun.commons.iam4j.identity.handler.JsonbTypeHandler.fromJson(user.getAttributesJson()),
                user.getCreatedAt() == null ? null : user.getCreatedAt().toInstant().toEpochMilli(),
                user.getUpdatedAt() == null ? null : user.getUpdatedAt().toInstant().toEpochMilli()
        );
    }

    private UserPhoneDto toPhoneDto(IamUserPhoneDO p) {
        String phonePlain = p.getPhoneEncrypted() == null ? null
                : AesGcmCryptoUtil.decrypt(kmsClient.getAesKey(), new String(p.getPhoneEncrypted(), StandardCharsets.UTF_8));
        return new UserPhoneDto(
                String.valueOf(p.getId()),
                String.valueOf(p.getUserId()),
                phonePlain,
                p.getIsPrimary(),
                p.getCreatedAt() == null ? null : p.getCreatedAt().toInstant().toEpochMilli()
        );
    }

    private UserEmailDto toEmailDto(IamUserEmailDO e) {
        return new UserEmailDto(
                String.valueOf(e.getId()),
                String.valueOf(e.getUserId()),
                e.getEmail(),
                e.getIsPrimary(),
                e.getCreatedAt() == null ? null : e.getCreatedAt().toInstant().toEpochMilli()
        );
    }

    private UserThirdPartyBindDto toBindDto(IamUserThirdPartyBindDO b) {
        IamPlatformDO p = platformMapper.selectById(b.getPlatformId());
        UserThirdPartyBindDto.Platform plat = p == null
                ? new UserThirdPartyBindDto.Platform("", "", "")
                : new UserThirdPartyBindDto.Platform(p.getPlatformType(), p.getPlatformName(), p.getIconUrl());
        return new UserThirdPartyBindDto(
                String.valueOf(b.getId()),
                String.valueOf(b.getUserId()),
                plat,
                b.getThirdPartyUid(),
                b.getThirdPartyUnionid(),
                b.getNickname(),
                b.getAvatarUrl(),
                fun.commons.iam4j.identity.handler.JsonbTypeHandler.fromJson(b.getExtraJson()),
                b.getBoundAt() == null ? null : b.getBoundAt().toInstant().toEpochMilli()
        );
    }
}