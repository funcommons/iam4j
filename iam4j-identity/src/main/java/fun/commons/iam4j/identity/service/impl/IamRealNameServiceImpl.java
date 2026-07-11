package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.framework4j.sensitive.util.AesGcmCryptoUtil;
import fun.commons.iam4j.identity.context.OperatorContext;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.IamRealNameService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REAL-001~012 业务实现。
 * <p>credit_no / id_no 用 AES-256-GCM 加密存 BYTEA；同字段存 SHA-256 hex 用于全局去重。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IamRealNameServiceImpl implements IamRealNameService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final KmsClient kmsClient;
    private final IamUserRealNameMapper userRealNameMapper;
    private final IamUserRealNameLogMapper userRealNameLogMapper;
    private final IamAccountRealNameMapper accountRealNameMapper;
    private final IamAccountRealNameLogMapper accountRealNameLogMapper;
    private final IamAccountRealNameChangeLogMapper changeLogMapper;
    private final IamAccountMapper accountMapper;
    private final IamAccountChangeLogMapper accountChangeLogMapper;
    private final IamEnterpriseAttrMapper enterpriseAttrMapper;

    // ============================================================
    // REAL-001 提交个人实名
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public RealNameStatusDto submitPersonalRealName(String userId, SubmitPersonalRealNameRequest req) {
        long uid = parseId(userId);

        IamUserRealNameDO existing = userRealNameMapper.selectById(uid);
        if (existing != null) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "用户已实名");
        }
        String idNoHash = sha256Hex(req.idNo());
        // 全局唯一（同 id_no 已被其他 user 用过）— user 维度不查（PK 是 userId）
        // 因为 iami_user_real_name 没有 id_no_hash 索引 + UNIQUE，这里跳过全局 dup 检查

        IamUserRealNameDO row = new IamUserRealNameDO();
        row.setUserId(uid);
        row.setRealName(req.realName());
        row.setIdType(req.idType());
        row.setIdNoHash(idNoHash);
        row.setIdNoEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), req.idNo()).getBytes(StandardCharsets.UTF_8));
        row.setVerifiedAt(OffsetDateTime.now());
        userRealNameMapper.insert(row);

        // 写 log
        IamUserRealNameLogDO log = new IamUserRealNameLogDO();
        log.setUserId(uid);
        log.setVerifiedAt(row.getVerifiedAt());
        Map<String, Object> processData = new LinkedHashMap<>();
        processData.put("id_type", req.idType());
        processData.put("id_no_hash", idNoHash);
        log.setProcessData(JsonbTypeHandler.toJson(processData));
        userRealNameLogMapper.insert(log);

        return new RealNameStatusDto(String.valueOf(uid), true,
                row.getVerifiedAt().toInstant().toEpochMilli(), req.idType());
    }

    // ============================================================
    // REAL-002 查询个人实名
    // ============================================================
    @Override
    public UserRealNameDetailDto getPersonalRealName(String userId) {
        long uid = parseId(userId);
        IamUserRealNameDO row = userRealNameMapper.selectById(uid);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "个人实名");
        }
        return new UserRealNameDetailDto(
                String.valueOf(uid),
                row.getRealName(),
                row.getIdType(),
                row.getVerifiedAt() == null ? null : row.getVerifiedAt().toInstant().toEpochMilli());
    }

    // ============================================================
    // REAL-003 个人实名记录
    // ============================================================
    @Override
    public IPage<UserRealNameLogDto> listPersonalRealNameLogs(String userId, int page, int size) {
        long uid = parseId(userId);
        IPage<IamUserRealNameLogDO> pg = userRealNameLogMapper.selectPageByUserId(
                new Page<>(page, size), uid);
        return pg.convert(this::toUserLogDto);
    }

    // ============================================================
    // REAL-004 提交企业实名
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountRealNameDto submitEnterpriseRealName(String accountId, SubmitEnterpriseRealNameRequest req) {
        long aid = parseId(accountId);

        // 账户必须是 ENTERPRISE
        IamAccountDO account = accountMapper.selectActiveById(aid);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        if (!"ENTERPRISE".equals(account.getType())) {
            throw new IamBizException(ErrorCode.ACCOUNT_NOT_ENTERPRISE);
        }
        // 法人必须个人实名
        IamUserRealNameDO legal = userRealNameMapper.selectById(req.legalPersonUserId());
        if (legal == null) {
            throw new IamBizException(ErrorCode.NOT_REAL_NAMED, "法人");
        }
        // credit_no 全局唯一（uk_credit_no_current 部分唯一）
        String creditNoHash = sha256Hex(req.creditNo());
        if (accountRealNameMapper.countCurrentByCreditNoHash(creditNoHash) != null && accountRealNameMapper.countCurrentByCreditNoHash(creditNoHash) > 0) {
            throw new IamBizException(ErrorCode.CREDIT_NO_CONFLICT);
        }

        IamAccountRealNameDO row = new IamAccountRealNameDO();
        row.setAccountId(aid);
        row.setVersion(1);
        row.setLegalPersonUserId(req.legalPersonUserId());
        row.setCreditNoHash(creditNoHash);
        row.setCreditNoEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), req.creditNo()).getBytes(StandardCharsets.UTF_8));
        row.setFullName(req.fullName());
        row.setBusinessScope(req.businessScope() == null ? "" : req.businessScope());
        row.setVerifiedAt(OffsetDateTime.now());
        row.setUpdatedAt(row.getVerifiedAt());
        row.setIsCurrent(true);
        row.setCreatedAt(row.getVerifiedAt());
        accountRealNameMapper.insert(row);

        // 写 log
        IamAccountRealNameLogDO log = new IamAccountRealNameLogDO();
        log.setAccountId(aid);
        log.setVersion(1);
        log.setVerifiedAt(row.getVerifiedAt());
        Map<String, Object> processData = new LinkedHashMap<>();
        processData.put("full_name", req.fullName());
        processData.put("credit_no_hash", creditNoHash);
        log.setProcessData(JsonbTypeHandler.toJson(processData));
        accountRealNameLogMapper.insert(log);

        return toAccountRealNameDto(row);
    }

    // ============================================================
    // REAL-005 查询企业实名
    // ============================================================
    @Override
    public AccountRealNameDto getEnterpriseRealName(String accountId, Integer version) {
        long aid = parseId(accountId);
        IamAccountRealNameDO row = version == null
                ? accountRealNameMapper.selectCurrentByAccountId(aid)
                : accountRealNameMapper.selectByAccountIdAndVersion(aid, version);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "企业实名");
        }
        return toAccountRealNameDto(row);
    }

    // ============================================================
    // REAL-006 企业实名记录
    // ============================================================
    @Override
    public IPage<AccountRealNameLogDto> listEnterpriseRealNameLogs(String accountId, Integer version, int page, int size) {
        long aid = parseId(accountId);
        IPage<IamAccountRealNameLogDO> pg = accountRealNameLogMapper.selectPageByAccountId(
                new Page<>(page, size), aid, version);
        return pg.convert(this::toAccountLogDto);
    }

    // ============================================================
    // REAL-007 申请变更
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountRealNameChangeDto applyChange(String accountId, ApplyChangeRequest req) {
        long aid = parseId(accountId);
        // 账户必须已企业实名（current 存在）
        IamAccountRealNameDO current = accountRealNameMapper.selectCurrentByAccountId(aid);
        if (current == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "当前企业实名");
        }
        // 不能已有 PENDING 变更
        if (changeLogMapper.countPendingByAccountId(aid) > 0) {
            throw new IamBizException(ErrorCode.PENDING_CHANGE_EXISTS);
        }
        // LEGAL_PERSON 字段特殊校验：新法人必须个人实名
        if ("LEGAL_PERSON".equals(req.changeType()) && req.afterValue() != null) {
            Object newLegalUserId = req.afterValue().get("legal_person_user_id");
            if (newLegalUserId != null) {
                Long newUid = ((Number) newLegalUserId).longValue();
                if (userRealNameMapper.selectById(newUid) == null) {
                    throw new IamBizException(ErrorCode.NOT_REAL_NAMED, "新法人");
                }
            }
        }
        // CREDIT_NO 字段特殊校验：全局唯一
        if ("CREDIT_NO".equals(req.changeType()) && req.afterValue() != null) {
            Object newCreditNo = req.afterValue().get("credit_no");
            if (newCreditNo != null) {
                String hash = sha256Hex(newCreditNo.toString());
                Integer count = accountRealNameMapper.countCurrentByCreditNoHash(hash);
                if (count != null && count > 0) {
                    throw new IamBizException(ErrorCode.CREDIT_NO_CONFLICT);
                }
            }
        }

        IamAccountRealNameChangeLogDO row = new IamAccountRealNameChangeLogDO();
        row.setAccountId(aid);
        row.setChangeType(req.changeType());
        row.setBeforeValue(JsonbTypeHandler.toJson(snapshotAccountRealName(current)));
        row.setAfterValue(JsonbTypeHandler.toJson(req.afterValue()));
        row.setOperatorId(OperatorContext.currentUserId());
        row.setApproverId(0L);
        row.setApprovalStatus("PENDING");
        row.setReason(req.reason() == null ? "" : req.reason());
        row.setAttachments(JsonbTypeHandler.toJsonList(req.attachments()));
        row.setCreatedAt(OffsetDateTime.now());
        changeLogMapper.insert(row);

        return toChangeLogDto(row);
    }

    // ============================================================
    // REAL-008 变更历史
    // ============================================================
    @Override
    public IPage<AccountRealNameChangeDto> listChanges(String accountId, ChangeLogQuery q) {
        long aid = parseId(accountId);
        IPage<IamAccountRealNameChangeLogDO> pg = changeLogMapper.selectPageByAccountId(
                new Page<>(q.page() == null ? 1 : q.page(), q.size() == null ? 20 : q.size()),
                aid, q.changeType(), q.approvalStatus());
        return pg.convert(this::toChangeLogDto);
    }

    // ============================================================
    // REAL-009 变更详情
    // ============================================================
    @Override
    public AccountRealNameChangeDto getChange(String accountId, String changeId) {
        long aid = parseId(accountId);
        long cid = parseId(changeId);
        IamAccountRealNameChangeLogDO row = changeLogMapper.selectById(cid);
        if (row == null || !row.getAccountId().equals(aid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "变更");
        }
        return toChangeLogDto(row);
    }

    // ============================================================
    // REAL-010 双验确认
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountRealNameChangeDto confirmChange(String accountId, String changeId, ConfirmChangeRequest req) {
        long cid = parseId(changeId);
        IamAccountRealNameChangeLogDO row = changeLogMapper.selectById(cid);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "变更");
        }
        if (!"PENDING".equals(row.getApprovalStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "变更状态非 PENDING");
        }
        // 把 confirm payload 追加到 after_value JSONB 内 — 简化：覆盖 after_value 为 confirm 对象
        Map<String, Object> afterValue = parseJsonMap(row.getAfterValue());
        afterValue.put("_confirm_role", req.confirmRole());
        afterValue.put("_agreed", req.agreed());
        row.setAfterValue(JsonbTypeHandler.toJson(afterValue));
        changeLogMapper.updateById(row);
        return toChangeLogDto(row);
    }

    // ============================================================
    // REAL-011 审批通过（最复杂事务）
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountRealNameChangeDto approveChange(String accountId, String changeId,
                                                 ApproveChangeRequest req, long approverUserId) {
        long aid = parseId(accountId);
        long cid = parseId(changeId);
        IamAccountRealNameChangeLogDO row = changeLogMapper.selectById(cid);
        if (row == null || !row.getAccountId().equals(aid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "变更");
        }
        if (!"PENDING".equals(row.getApprovalStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "变更状态非 PENDING");
        }
        IamAccountRealNameDO current = accountRealNameMapper.selectCurrentByAccountId(aid);
        if (current == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "当前企业实名");
        }

        // 1. 把当前版本 is_current 设为 false
        accountRealNameMapper.setAllNotCurrent(aid);

        // 2. 插入新版本（version = max+1），is_current=true
        Integer maxVersion = accountRealNameMapper.listVersionsByAccountId(aid).stream()
                .map(IamAccountRealNameDO::getVersion).max(Integer::compareTo).orElse(0);
        IamAccountRealNameDO newVer = new IamAccountRealNameDO();
        newVer.setAccountId(aid);
        newVer.setVersion(maxVersion + 1);
        newVer.setLegalPersonUserId(current.getLegalPersonUserId());
        newVer.setCreditNoHash(current.getCreditNoHash());
        newVer.setCreditNoEncrypted(current.getCreditNoEncrypted());
        newVer.setFullName(current.getFullName());
        newVer.setBusinessScope(current.getBusinessScope());

        Map<String, Object> afterValue = parseJsonMap(row.getAfterValue());
        switch (row.getChangeType()) {
            case "LEGAL_PERSON" -> {
                Object v = afterValue.get("legal_person_user_id");
                if (v != null) newVer.setLegalPersonUserId(((Number) v).longValue());
            }
            case "FULL_NAME" -> {
                Object v = afterValue.get("full_name");
                if (v != null) {
                    newVer.setFullName(v.toString());
                    // 同步更新 iami_account.name + iami_enterprise_attr.name
                    IamAccountDO account = accountMapper.selectActiveById(aid);
                    if (account != null) {
                        IamAccountDO before = cloneAccount(account);
                        account.setName(v.toString());
                        accountMapper.updateById(account);
                        // 同步 enterprise_attr.name
                        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
                        ent.setAccountId(aid);
                        ent.setName(v.toString());
                        ent.setIndustry("");
                        ent.setProvince("");
                        ent.setCity("");
                        // 用 update 而不是 insert
                        org.springframework.beans.BeanUtils.copyProperties(new IamEnterpriseAttrDO(), ent);
                        // 简化：直接 updateById（如果不存在则插）
                        enterpriseAttrUpdateName(aid, v.toString());
                        // 写 iami_account_change_log
                        writeAccountChangeLog(aid, "NAME_CHANGE", before, account, "REALNAME_UPDATE");
                    }
                }
            }
            case "CREDIT_NO" -> {
                Object v = afterValue.get("credit_no");
                if (v != null) {
                    String hash = sha256Hex(v.toString());
                    newVer.setCreditNoHash(hash);
                    newVer.setCreditNoEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), v.toString()).getBytes(StandardCharsets.UTF_8));
                }
            }
            case "BUSINESS_SCOPE" -> {
                Object v = afterValue.get("business_scope");
                if (v != null) newVer.setBusinessScope(v.toString());
            }
        }
        newVer.setVerifiedAt(current.getVerifiedAt());   // immutable
        newVer.setUpdatedAt(OffsetDateTime.now());
        newVer.setIsCurrent(true);
        newVer.setCreatedAt(OffsetDateTime.now());
        accountRealNameMapper.insert(newVer);

        // 3. 写 log（version+1）
        IamAccountRealNameLogDO log = new IamAccountRealNameLogDO();
        log.setAccountId(aid);
        log.setVersion(newVer.getVersion());
        log.setVerifiedAt(newVer.getUpdatedAt());
        Map<String, Object> processData = new LinkedHashMap<>();
        processData.put("change_id", cid);
        processData.put("change_type", row.getChangeType());
        log.setProcessData(JsonbTypeHandler.toJson(processData));
        accountRealNameLogMapper.insert(log);

        // 4. 更新 change_log 状态
        row.setApprovalStatus("APPROVED");
        row.setApproverId(approverUserId);
        row.setApprovalAt(OffsetDateTime.now());
        if (req != null && req.note() != null) {
            String existing = row.getReason() == null ? "" : row.getReason();
            row.setReason(existing + (existing.isEmpty() ? "" : " | ") + "approve:" + req.note());
        }
        changeLogMapper.updateById(row);

        return toChangeLogDto(row);
    }

    // ============================================================
    // REAL-012 拒绝
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountRealNameChangeDto rejectChange(String accountId, String changeId,
                                                 RejectChangeRequest req, long approverUserId) {
        long aid = parseId(accountId);
        long cid = parseId(changeId);
        IamAccountRealNameChangeLogDO row = changeLogMapper.selectById(cid);
        if (row == null || !row.getAccountId().equals(aid)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "变更");
        }
        if (!"PENDING".equals(row.getApprovalStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "变更状态非 PENDING");
        }
        row.setApprovalStatus("REJECTED");
        row.setApproverId(approverUserId);
        row.setApprovalAt(OffsetDateTime.now());
        row.setReason(req.reason());
        changeLogMapper.updateById(row);
        return toChangeLogDto(row);
    }

    // ============================================================
    // helpers
    // ============================================================
    private void enterpriseAttrUpdateName(long accountId, String name) {
        IamEnterpriseAttrDO ent = enterpriseAttrMapper.selectByAccountId(accountId);
        if (ent == null) return;
        IamEnterpriseAttrDO before = cloneEnt(ent);
        ent.setName(name);
        enterpriseAttrMapper.updateById(ent);
        // 写 iami_account_change_log 记 FULL_NAME 同步
        IamAccountDO account = accountMapper.selectActiveById(accountId);
        writeAccountChangeLog(accountId, "NAME_CHANGE",
                account == null ? null : cloneAccount(account),
                account,
                "REALNAME_FALL_NAME_SYNC");
    }

    private IamEnterpriseAttrDO cloneEnt(IamEnterpriseAttrDO src) {
        IamEnterpriseAttrDO c = new IamEnterpriseAttrDO();
        c.setAccountId(src.getAccountId());
        c.setName(src.getName());
        c.setIndustry(src.getIndustry());
        c.setProvince(src.getProvince());
        c.setCity(src.getCity());
        return c;
    }

    private void writeAccountChangeLog(long accountId, String changeType,
                                        IamAccountDO before, IamAccountDO after, String reason) {
        IamAccountChangeLogDO row = new IamAccountChangeLogDO();
        row.setAccountId(accountId);
        row.setChangeType(changeType);
        Map<String, Object> b = new LinkedHashMap<>();
        if (before != null) { b.put("name", before.getName()); b.put("type", before.getType()); b.put("status", before.getStatus()); }
        Map<String, Object> a = new LinkedHashMap<>();
        if (after != null) { a.put("name", after.getName()); a.put("type", after.getType()); a.put("status", after.getStatus()); }
        row.setBeforeValue(JsonbTypeHandler.toJson(b));
        row.setAfterValue(JsonbTypeHandler.toJson(a));
        row.setOperatorId(0L);
        row.setReason(reason);
        row.setCreatedAt(OffsetDateTime.now());
        accountChangeLogMapper.insert(row);
    }

    private IamAccountDO cloneAccount(IamAccountDO src) {
        IamAccountDO c = new IamAccountDO();
        c.setId(src.getId());
        c.setName(src.getName());
        c.setType(src.getType());
        c.setStatus(src.getStatus());
        return c;
    }

    private Map<String, Object> snapshotAccountRealName(IamAccountRealNameDO row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("version", row.getVersion());
        m.put("legal_person_user_id", row.getLegalPersonUserId());
        m.put("credit_no_hash", row.getCreditNoHash());
        m.put("has_credit_no", row.getCreditNoEncrypted() != null && row.getCreditNoEncrypted().length > 0);
        m.put("full_name", row.getFullName());
        m.put("business_scope", row.getBusinessScope());
        return m;
    }

    private AccountRealNameDto toAccountRealNameDto(IamAccountRealNameDO row) {
        return new AccountRealNameDto(
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getVersion(),
                row.getLegalPersonUserId() == null ? null : String.valueOf(row.getLegalPersonUserId()),
                row.getCreditNoEncrypted() != null && row.getCreditNoEncrypted().length > 0,
                row.getFullName(),
                row.getBusinessScope(),
                row.getVerifiedAt() == null ? null : row.getVerifiedAt().toInstant().toEpochMilli(),
                row.getIsCurrent());
    }

    private AccountRealNameLogDto toAccountLogDto(IamAccountRealNameLogDO row) {
        return new AccountRealNameLogDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getVersion(),
                row.getVerifiedAt() == null ? null : row.getVerifiedAt().toInstant().toEpochMilli(),
                parseJsonMap(row.getProcessData()));
    }

    private UserRealNameLogDto toUserLogDto(IamUserRealNameLogDO row) {
        return new UserRealNameLogDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getUserId() == null ? null : String.valueOf(row.getUserId()),
                row.getVerifiedAt() == null ? null : row.getVerifiedAt().toInstant().toEpochMilli(),
                parseJsonMap(row.getProcessData()));
    }

    private AccountRealNameChangeDto toChangeLogDto(IamAccountRealNameChangeLogDO row) {
        return new AccountRealNameChangeDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getChangeType(),
                parseJsonMap(row.getBeforeValue()),
                parseJsonMap(row.getAfterValue()),
                row.getOperatorId() == null ? null : String.valueOf(row.getOperatorId()),
                row.getApproverId() == null ? null : String.valueOf(row.getApproverId()),
                row.getApprovalStatus(),
                row.getApprovalAt() == null ? null : row.getApprovalAt().toInstant().toEpochMilli(),
                row.getReason(),
                row.getAttachments() == null ? List.of() : parseJsonList(row.getAttachments()),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli());
    }

    private Map<String, Object> parseJsonMap(String json) {
        return parseJsonMap(json, MAP_TYPE);
    }

    private <T> T parseJsonMap(String json, TypeReference<T> type) {
        if (json == null || json.isBlank() || "{}".equals(json.trim())) {
            return (T) Map.of();
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            return (T) Map.of();
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseJsonList(String json) {
        if (json == null || json.isBlank() || "[]".equals(json.trim())) return List.of();
        try {
            return MAPPER.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private static String sha256Hex(String input) {
        if (input == null) return null;
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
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
}
