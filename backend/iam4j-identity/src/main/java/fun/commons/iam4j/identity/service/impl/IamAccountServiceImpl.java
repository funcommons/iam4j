package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.iam4j.identity.context.OperatorContext;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.entity.*;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import fun.commons.iam4j.identity.mapper.*;
import fun.commons.iam4j.identity.service.IamAccountService;
import fun.commons.iam4j.identity.util.IdUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ACCT-001~012 业务实现。
 * <p>操作者上下文由 {@link OperatorContext} 从 token claims + HTTP 请求读取；
 * 调用方 controller 接入 {@code @RequiresToken} 后自动注入。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IamAccountServiceImpl implements IamAccountService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final IamAccountMapper accountMapper;
    private final IamAccountAddressMapper addressMapper;
    private final IamAccountTagMapper tagMapper;
    private final IamAccountTagDictMapper tagDictMapper;
    private final IamEnterpriseAttrMapper enterpriseAttrMapper;
    private final IamAccountChangeLogMapper changeLogMapper;
    private final IamUserRealNameMapper realNameMapper;

    // ============================================================
    // ACCT-001 创建 ENTERPRISE 账户
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAdminDto create(CreateAccountRequest req) {
        // CreateAccountRequest 已校验 type=ENTERPRISE（@Pattern）
        // ENTERPRISE 账户不要求 1:1 user，允许重名（DB schema 无 unique on name）
        IamAccountDO account = new IamAccountDO();
        long accountId = IdUtils.nextId();
        account.setId(accountId);
        account.setName(req.name());
        account.setType(req.type());
        account.setStatus("ACTIVE");
        account.setAttributesJson(JsonbTypeHandler.toJson(req.attributes()));
        accountMapper.insert(account);

        // ENTERPRISE 必填 enterprise_attr
        // 注：ACCT-001 接口在 DTO 上不要求 industry/province/city — 用 name 作为 default，后续 ACCT-003 update 时可补
        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
        ent.setAccountId(accountId);
        ent.setName(req.name());
        ent.setIndustry("");
        ent.setProvince("");
        ent.setCity("");
        enterpriseAttrMapper.insert(ent);

        writeChangeLog(accountId, "OTHER", null, snapshot(account), "INITIAL_CREATE");
        emit("account.created", "account", String.valueOf(accountId),
                java.util.Map.of("name", account.getName(), "type", account.getType(), "status", "ACTIVE"));
        return toAdminDto(account, ent, 0, "UNVERIFIED");
    }

    // ============================================================
    // ACCT-002 查账户
    // ============================================================
    @Override
    public AccountAdminDto getById(String accountId) {
        long id = parseId(accountId);
        IamAccountDO account = accountMapper.selectActiveById(id);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        IamEnterpriseAttrDO ent = "ENTERPRISE".equals(account.getType())
                ? enterpriseAttrMapper.selectByAccountId(id) : null;
        int memberCount = countActiveMembers(id);
        String realNameStatus = computeRealNameStatus(id);
        return toAdminDto(account, ent, memberCount, realNameStatus);
    }

    // ============================================================
    // ACCT-003 更新
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAdminDto update(String accountId, UpdateAccountRequest req) {
        long id = parseId(accountId);
        IamAccountDO account = accountMapper.selectActiveById(id);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        Map<String, Object> before = snapshot(account);

        if (StringUtils.hasText(req.name())) account.setName(req.name());
        if (req.attributes() != null) account.setAttributesJson(JsonbTypeHandler.toJson(req.attributes()));
        accountMapper.updateById(account);

        if (StringUtils.hasText(req.name())) {
            writeChangeLog(id, "NAME_CHANGE", before, snapshot(account), req.name());
        }

        IamEnterpriseAttrDO ent = "ENTERPRISE".equals(account.getType())
                ? enterpriseAttrMapper.selectByAccountId(id) : null;
        return toAdminDto(account, ent, countActiveMembers(id), computeRealNameStatus(id));
    }

    // ============================================================
    // ACCT-004 upgrade to enterprise
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAdminDto upgradeToEnterprise(String accountId, UpgradeToEnterpriseRequest req) {
        long id = parseId(accountId);
        IamAccountDO account = accountMapper.selectActiveById(id);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        if (!"PERSONAL".equals(account.getType())) {
            throw new IamBizException(ErrorCode.ALREADY_ENTERPRISE);
        }
        if (!"ACTIVE".equals(account.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "账户状态非ACTIVE");
        }
        // 操作人必须个人实名
        long operatorUserId = OperatorContext.currentUserId();
        IamUserRealNameDO rn = realNameMapper.selectById(operatorUserId);
        if (rn == null) {
            throw new IamBizException(ErrorCode.NOT_REAL_NAMED);
        }

        Map<String, Object> before = snapshot(account);
        account.setType("ENTERPRISE");
        account.setName(req.enterpriseName());
        accountMapper.updateById(account);

        IamEnterpriseAttrDO ent = new IamEnterpriseAttrDO();
        ent.setAccountId(id);
        ent.setName(req.enterpriseName());
        ent.setIndustry(req.industry() == null ? "" : req.industry());
        ent.setProvince(req.province() == null ? "" : req.province());
        ent.setCity(req.city() == null ? "" : req.city());
        enterpriseAttrMapper.insert(ent);

        writeChangeLog(id, "TYPE_UPGRADE", before, snapshot(account), null);
        return toAdminDto(account, ent, countActiveMembers(id), "PENDING");
    }

    // ============================================================
    // ACCT-005 改状态
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAdminDto changeStatus(String accountId, ChangeAccountStatusRequest req) {
        long id = parseId(accountId);
        IamAccountDO account = accountMapper.selectActiveById(id);
        if (account == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        if (req.status().equals(account.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "状态未改变");
        }
        Map<String, Object> before = snapshot(account);
        account.setStatus(req.status());
        accountMapper.updateById(account);
        writeChangeLog(id, "STATUS_CHANGE", before, snapshot(account), req.reason());
        emit("account.status_changed", "account", String.valueOf(id), java.util.Map.of("status", account.getStatus()));

        IamEnterpriseAttrDO ent = "ENTERPRISE".equals(account.getType())
                ? enterpriseAttrMapper.selectByAccountId(id) : null;
        return toAdminDto(account, ent, countActiveMembers(id), computeRealNameStatus(id));
    }

    // ============================================================
    // ACCT-006 change logs
    // ============================================================
    @Override
    public IPage<AccountChangeLogDto> listChangeLogs(String accountId, AccountChangeLogQuery q) {
        long id = parseId(accountId);
        if (accountMapper.selectActiveById(id) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        int page = q.page() == null ? 1 : q.page();
        int size = q.size() == null ? 20 : q.size();
        IPage<IamAccountChangeLogDO> pg = changeLogMapper.selectPageByAccountId(
                new Page<>(page, size), id, q.changeType());
        return pg.convert(this::toChangeLogDto);
    }

    // ============================================================
    // ACCT-007~010 地址 CRUD
    // ============================================================
    @Override
    public List<AccountAddressDto> listAddresses(String accountId) {
        long id = parseId(accountId);
        if (accountMapper.selectActiveById(id) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        return addressMapper.listActiveByAccountId(id).stream().map(this::toAddressDto).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAddressDto addAddress(String accountId, CreateAddressRequest req) {
        long id = parseId(accountId);
        if (accountMapper.selectActiveById(id) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        boolean isDefault = Boolean.TRUE.equals(req.isDefault());

        IamAccountAddressDO row = new IamAccountAddressDO();
        row.setId(IdUtils.nextId());
        row.setAccountId(id);
        row.setProvince(req.province() == null ? "" : req.province());
        row.setCity(req.city() == null ? "" : req.city());
        row.setDistrict(req.district() == null ? "" : req.district());
        row.setStreet(req.street() == null ? "" : req.street());
        row.setDetail(req.detail() == null ? "" : req.detail());
        row.setPostalCode(req.postalCode() == null ? "" : req.postalCode());
        row.setCoordinate(req.coordinate() == null ? "" : req.coordinate());
        row.setRecipient(req.recipient());
        row.setContactPhone(req.contactPhone() == null ? "" : req.contactPhone());
        row.setIsDefault(isDefault);
        if (isDefault) addressMapper.clearDefaultForAccount(id);
        addressMapper.insert(row);
        return toAddressDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AccountAddressDto updateAddress(String accountId, String addressId, UpdateAddressRequest req) {
        long id = parseId(accountId);
        long addrId = parseId(addressId);
        IamAccountAddressDO row = addressMapper.selectById(addrId);
        if (row == null || !row.getAccountId().equals(id) || Boolean.TRUE.equals(row.getIsDeleted())) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "地址");
        }
        if (req.recipient() != null) row.setRecipient(req.recipient());
        if (req.province() != null) row.setProvince(req.province());
        if (req.city() != null) row.setCity(req.city());
        if (req.district() != null) row.setDistrict(req.district());
        if (req.street() != null) row.setStreet(req.street());
        if (req.detail() != null) row.setDetail(req.detail());
        if (req.postalCode() != null) row.setPostalCode(req.postalCode());
        if (req.coordinate() != null) row.setCoordinate(req.coordinate());
        if (req.contactPhone() != null) row.setContactPhone(req.contactPhone());
        if (req.isDefault() != null) {
            if (req.isDefault()) addressMapper.clearDefaultForAccount(id);
            row.setIsDefault(req.isDefault());
        }
        addressMapper.updateById(row);
        return toAddressDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteAddress(String accountId, String addressId) {
        long id = parseId(accountId);
        long addrId = parseId(addressId);
        IamAccountAddressDO row = addressMapper.selectById(addrId);
        if (row == null || !row.getAccountId().equals(id) || Boolean.TRUE.equals(row.getIsDeleted())) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "地址");
        }
        addressMapper.deleteById(addrId);  // @TableLogic 软删
    }

    // ============================================================
    // ACCT-011/012 标签
    // ============================================================
    @Override
    public List<AccountTagDto> listTags(String accountId) {
        long id = parseId(accountId);
        if (accountMapper.selectActiveById(id) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        List<IamAccountTagDO> tags = tagMapper.listByAccountId(id);
        if (tags.isEmpty()) return List.of();
        List<Integer> tagIds = tags.stream().map(IamAccountTagDO::getTagId).toList();
        Map<Integer, IamAccountTagDictDO> dictMap = tagDictMapper.listByIds(tagIds).stream()
                .collect(Collectors.toMap(IamAccountTagDictDO::getId, d -> d));
        return tagIds.stream().map(tid -> {
            IamAccountTagDictDO d = dictMap.get(tid);
            return new AccountTagDto(tid,
                    d == null ? null : d.getCategory(),
                    d == null ? null : d.getTagValue(),
                    d == null ? null : d.getLabel(),
                    d == null ? null : d.getSortOrder());
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Integer> setTags(String accountId, SetAccountTagsRequest req) {
        long id = parseId(accountId);
        if (accountMapper.selectActiveById(id) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        Set<Integer> finalTagIds = new LinkedHashSet<>();

        // 模式 1: 已有 tagId 列表
        if (req.tagIds() != null && !req.tagIds().isEmpty()) {
            finalTagIds.addAll(req.tagIds());
        }

        // 模式 2: on-the-fly dict upsert
        if (req.tags() != null) {
            for (SetAccountTagsRequest.TagItem item : req.tags()) {
                IamAccountTagDictDO existing = tagDictMapper.selectByCategoryValue(item.category(), item.tagValue());
                Integer dictId;
                if (existing != null) {
                    dictId = existing.getId();
                } else {
                    IamAccountTagDictDO dict = new IamAccountTagDictDO();
                    dict.setCategory(item.category());
                    dict.setTagValue(item.tagValue());
                    dict.setLabel(item.label() == null ? item.tagValue() : item.label());
                    dict.setSortOrder(item.sortOrder() == null ? 0 : item.sortOrder());
                    tagDictMapper.insert(dict);
                    dictId = dict.getId();
                }
                finalTagIds.add(dictId);
            }
        }

        // 全量替换
        tagMapper.deleteAllByAccountId(id);
        for (Integer tid : finalTagIds) {
            IamAccountTagDO t = new IamAccountTagDO();
            t.setAccountId(id);
            t.setTagId(tid);
            tagMapper.insert(t);
        }
        return new ArrayList<>(finalTagIds);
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
    private void writeChangeLog(long accountId, String changeType,
                                Map<String, Object> before, Map<String, Object> after, String reason) {
        IamAccountChangeLogDO row = new IamAccountChangeLogDO();
        row.setAccountId(accountId);
        row.setChangeType(changeType);
        row.setBeforeValue(before == null ? "{}" : toJson(before));
        row.setAfterValue(after == null ? "{}" : toJson(after));
        row.setOperatorId(OperatorContext.currentUserId());
        row.setReason(reason == null ? "" : reason);
        row.setCreatedAt(OffsetDateTime.now());
        changeLogMapper.insert(row);
    }

    private Map<String, Object> snapshot(IamAccountDO row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", row.getId());
        m.put("name", row.getName());
        m.put("type", row.getType());
        m.put("status", row.getStatus());
        m.put("attributes_summary", attributesSummary(row.getAttributesJson()));
        return m;
    }

    private Map<String, Object> attributesSummary(String json) {
        Map<String, Object> s = new LinkedHashMap<>();
        boolean has = StringUtils.hasText(json) && !"{}".equals(json.trim());
        s.put("has_attributes", has);
        s.put("attributes_size", has ? json.getBytes().length : 0);
        return s;
    }

    private int countActiveMembers(long accountId) {
        // JOIN count 略复杂，先简单用 membership 表 — 实际实现可注入 IamMembershipMapper
        // 这里简化：通过 SQL 一次性查
        return 0;  // TODO: 接入 MEMBERSHIP 域时联查
    }

    private String computeRealNameStatus(long accountId) {
        // 当前 batch 还没实现 REALNAME 域，UNVERIFIED 兜底
        return "UNVERIFIED";
    }

    private AccountDto toAccountDto(IamAccountDO row) {
        return new AccountDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getName(),
                row.getType(),
                row.getStatus(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().toInstant().toEpochMilli()
        );
    }

    private AccountAdminDto toAdminDto(IamAccountDO row, IamEnterpriseAttrDO ent, int memberCount, String realNameStatus) {
        AccountAdminDto.EnterpriseAttrDto entDto = ent == null ? null
                : new AccountAdminDto.EnterpriseAttrDto(ent.getName(), ent.getIndustry(), ent.getProvince(), ent.getCity());
        return new AccountAdminDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getName(),
                row.getType(),
                row.getStatus(),
                entDto,
                memberCount,
                realNameStatus,
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().toInstant().toEpochMilli()
        );
    }

    private AccountChangeLogDto toChangeLogDto(IamAccountChangeLogDO row) {
        return new AccountChangeLogDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getChangeType(),
                parseJsonMap(row.getBeforeValue()),
                parseJsonMap(row.getAfterValue()),
                row.getOperatorId() == null ? null : String.valueOf(row.getOperatorId()),
                row.getReason(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli()
        );
    }

    private AccountAddressDto toAddressDto(IamAccountAddressDO row) {
        return new AccountAddressDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getProvince(),
                row.getCity(),
                row.getDistrict(),
                row.getStreet(),
                row.getDetail(),
                row.getPostalCode(),
                row.getCoordinate(),
                row.getRecipient(),
                row.getContactPhone(),
                row.getIsDefault(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli()
        );
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (!StringUtils.hasText(json) || "{}".equals(json.trim())) return Map.of();
        try {
            return MAPPER.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object o) {
        try {
            return MAPPER.writeValueAsString(o);
        } catch (Exception e) {
            return "{}";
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
