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
import fun.commons.iam4j.identity.service.IamMembershipService;
import fun.commons.iam4j.identity.util.IdUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * MEMB-001~021 业务实现。
 * <p>owner/legal_person 角色保护（10609/10610）下迭代接入；当前简化版本只做基础校验。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IamMembershipServiceImpl implements IamMembershipService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final IamAccountRoleMapper roleMapper;
    private final IamMembershipMapper membershipMapper;
    private final IamMembershipTagMapper tagMapper;
    private final IamMembershipTagDictMapper tagDictMapper;
    private final IamMembershipAuditLogMapper auditLogMapper;
    private final IamAccountMapper accountMapper;
    private final IamUserMapper userMapper;   // USER-005/006 查 user nickname/avatar
    private final IamUserPhoneMapper phoneMapper;   // batch-import 用 phone 找 user

    /**
     * 批量操作逐行独立事务模板（P1 事务语义重构）。
     * 运行期由 Spring 注入（Boot 自动配置的 TransactionTemplate）；
     * 单元测试直接 new 实例时为 null，退化为无事务直跑（mapper 全 mock，无副作用）。
     */
    @Autowired(required = false)
    private TransactionTemplate rowTx;

    /** 在独立事务中执行单行写入；无模板时（单测）直接执行。 */
    private void inRowTx(Runnable r) {
        if (rowTx == null) {
            r.run();
        } else {
            rowTx.executeWithoutResult(s -> r.run());
        }
    }

    // ============================================================
    // 角色 CRUD (MEMB-001~004)
    // ============================================================
    @Override
    public List<RoleDto> listRoles(Long accountId) {
        return roleMapper.listByAccountOrSystem(accountId).stream()
                .map(this::toRoleDto).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleDto createRole(Long accountId, CreateRoleRequest req) {
        if (accountMapper.selectActiveById(accountId) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        if (roleMapper.selectByAccountIdAndName(accountId, req.name()) != null) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "角色名");
        }
        IamAccountRoleDO row = new IamAccountRoleDO();
        row.setId(IdUtils.nextId());
        row.setAccountId(accountId);
        row.setName(req.name());
        row.setDisplayName(req.displayName() == null ? "" : req.displayName());
        row.setIsSystem(false);
        row.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        roleMapper.insert(row);
        return toRoleDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public RoleDto updateRole(Long accountId, Long roleId, UpdateRoleRequest req) {
        IamAccountRoleDO row = roleMapper.selectById(roleId);
        if (row == null || !row.getAccountId().equals(accountId)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "角色");
        }
        if (Boolean.TRUE.equals(row.getIsSystem())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "系统角色不可改");
        }
        if (req.displayName() != null) row.setDisplayName(req.displayName());
        if (req.sortOrder() != null) row.setSortOrder(req.sortOrder());
        roleMapper.updateById(row);
        return toRoleDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRole(Long accountId, Long roleId) {
        IamAccountRoleDO row = roleMapper.selectById(roleId);
        if (row == null || !row.getAccountId().equals(accountId)) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "角色");
        }
        if (Boolean.TRUE.equals(row.getIsSystem())) {
            throw new IamBizException(ErrorCode.SYSTEM_ROLE_NOT_DELETABLE);
        }
        if (membershipMapper.countActiveByAccountUserRole(accountId, 0L, roleId) > 0) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "角色仍有 ACTIVE 成员");
        }
        roleMapper.deleteById(roleId);
    }

    // ============================================================
    // 邀请 (MEMB-005~008)
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public InvitationDto invite(Long accountId, InviteMemberRequest req) {
        if (accountMapper.selectActiveById(accountId) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        if (userMapper.selectById(req.userId()) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "用户");
        }
        IamAccountRoleDO role = roleMapper.selectById(req.roleId());
        if (role == null || (!role.getAccountId().equals(accountId) && !Boolean.TRUE.equals(role.getIsSystem()))) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "角色");
        }
        if (membershipMapper.countActiveByAccountUserRole(accountId, req.userId(), req.roleId()) > 0) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "用户已激活该角色");
        }
        // P0-2: 成员配额检查 — 默认上限 100（生产可改 enterprise_attr.max_members 配置）
        long activeCount = membershipMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<IamMembershipDO>()
                        .eq(IamMembershipDO::getAccountId, accountId)
                        .eq(IamMembershipDO::getStatus, "ACTIVE")
                        .eq(IamMembershipDO::getIsDeleted, false));
        if (activeCount >= 100) {
            throw new IamBizException(ErrorCode.MEMBER_QUOTA_EXCEEDED);
        }
        IamMembershipDO row = new IamMembershipDO();
        row.setId(IdUtils.nextId());
        row.setAccountId(accountId);
        row.setUserId(req.userId());
        row.setRoleId(req.roleId());
        row.setStatus("PENDING");
        row.setInvitedBy(OperatorContext.currentUserId());
        row.setRemark(req.remark() == null ? "" : req.remark());
        // P1 并发兜底：uk_membership_active 部分唯一索引冲突 → 10401（check-then-act 竞态时触发）
        try {
            membershipMapper.insert(row);
        } catch (DuplicateKeyException e) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "用户已激活该角色");
        }

        writeAudit(row, "INVITE", null, snapshotMembership(row), OperatorContext.currentUserId(), "邀请成员");
        emit("membership.invited", "membership", String.valueOf(row.getId()), java.util.Map.of(
                "account_id", String.valueOf(row.getAccountId()), "user_id", String.valueOf(row.getUserId()),
                "role_id", String.valueOf(row.getRoleId())));
        return toInvitationDto(row, req.userId(), role.getName());
    }

    @Override
    public List<InvitationDto> listPendingInvitations(Long accountId) {
        return membershipMapper.listPendingByAccountId(accountId).stream()
                .map(this::toInvitationFromMembership).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MembershipDto accept(Long invitationId) {
        IamMembershipDO row = membershipMapper.selectPendingById(invitationId);
        if (row == null) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "邀请状态非 PENDING");
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setStatus("ACTIVE");
        row.setJoinedAt(OffsetDateTime.now());
        row.setUpdatedAt(row.getJoinedAt());
        membershipMapper.updateById(row);
        writeAudit(row, "ACCEPT", snapshotMembership(before), snapshotMembership(row), OperatorContext.currentUserId(), "接受邀请");
        emit("membership.accepted", "membership", String.valueOf(row.getId()), java.util.Map.of(
                "account_id", String.valueOf(row.getAccountId()), "user_id", String.valueOf(row.getUserId())));
        return toMembershipDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MembershipDto reject(Long invitationId, String reason) {
        IamMembershipDO row = membershipMapper.selectPendingById(invitationId);
        if (row == null) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "邀请状态非 PENDING");
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setStatus("REJECTED");
        row.setLeftAt(OffsetDateTime.now());
        row.setUpdatedAt(row.getLeftAt());
        membershipMapper.updateById(row);
        writeAudit(row, "REJECT", snapshotMembership(before), snapshotMembership(row), OperatorContext.currentUserId(), reason);
        return toMembershipDto(row);
    }

    // ============================================================
    // 成员 (MEMB-009~014)
    // ============================================================
    @Override
    public IPage<MembershipDto> pageMembers(Long accountId, String status, Long roleId, int page, int size) {
        IPage<IamMembershipDO> pg = membershipMapper.pageMembers(
                new Page<>(page, size), accountId, status, roleId);
        // P1-1 修复：批量预加载 user/role 避免 N+1
        List<IamMembershipDO> rows = pg.getRecords();
        if (rows.isEmpty()) return pg.convert(this::toMembershipDto);
        List<Long> userIds = rows.stream().map(IamMembershipDO::getUserId).distinct().toList();
        List<Long> roleIds = rows.stream().map(IamMembershipDO::getRoleId).distinct().toList();
        Map<Long, IamUserDO> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                    .collect(Collectors.toMap(IamUserDO::getId, u -> u));
        Map<Long, IamAccountRoleDO> roleMap = roleIds.isEmpty() ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                    .collect(Collectors.toMap(IamAccountRoleDO::getId, r -> r));
        return pg.convert(row -> toMembershipDto(row, userMap, roleMap));
    }

    @Override
    public MembershipDto getMember(Long accountId, Long userId) {
        IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员");
        }
        return toMembershipDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MembershipDto changeMemberRole(Long accountId, Long userId, Long roleId) {
        IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员");
        }
        IamAccountRoleDO newRole = roleMapper.selectById(roleId);
        if (newRole == null || (!newRole.getAccountId().equals(accountId) && !Boolean.TRUE.equals(newRole.getIsSystem()))) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "角色");
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setRoleId(roleId);
        membershipMapper.updateById(row);
        writeAudit(row, "ROLE_CHANGE", snapshotMembership(before), snapshotMembership(row), 0L, "改角色为 " + roleId);
        emit("membership.role_changed", "membership", String.valueOf(row.getId()), java.util.Map.of(
                "account_id", String.valueOf(row.getAccountId()), "user_id", String.valueOf(row.getUserId()),
                "role_id", String.valueOf(roleId)));
        return toMembershipDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MembershipDto changeMemberStatus(Long accountId, Long userId, String status, String reason) {
        IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员");
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setStatus(status);
        membershipMapper.updateById(row);
        writeAudit(row, "SUSPEND".equals(status) ? "SUSPEND" : "RESUME",
                snapshotMembership(before), snapshotMembership(row), 0L, reason);
        return toMembershipDto(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeMember(Long accountId, Long userId, String reason) {
        IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员");
        }
        // P0-2: owner / legal_person 角色保护 — 系统角色不可直接移除
        IamAccountRoleDO role = roleMapper.selectById(row.getRoleId());
        if (role != null && Boolean.TRUE.equals(role.getIsSystem())) {
            String name = role.getName();
            if ("owner".equalsIgnoreCase(name)) {
                throw new IamBizException(ErrorCode.OWNER_NOT_REMOVABLE);
            }
            if ("legal_person".equalsIgnoreCase(name)) {
                throw new IamBizException(ErrorCode.LEGAL_PERSON_NOT_REMOVABLE);
            }
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setStatus("REMOVED");
        row.setLeftAt(OffsetDateTime.now());
        row.setUpdatedAt(row.getLeftAt());
        membershipMapper.updateById(row);
        writeAudit(row, "REMOVE", snapshotMembership(before), snapshotMembership(row), 0L, reason);
        emit("membership.removed", "membership", String.valueOf(row.getId()), java.util.Map.of(
                "account_id", String.valueOf(row.getAccountId()), "user_id", String.valueOf(row.getUserId())));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public MembershipDto leaveAccount(Long accountId, Long userId) {
        IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员");
        }
        IamMembershipDO before = cloneSnapshot(row);
        row.setStatus("REMOVED");
        row.setLeftAt(OffsetDateTime.now());
        row.setUpdatedAt(row.getLeftAt());
        membershipMapper.updateById(row);
        writeAudit(row, "LEAVE", snapshotMembership(before), snapshotMembership(row), userId, "主动退出");
        return toMembershipDto(row);
    }

    // ============================================================
    // 审计 + 标签 (MEMB-015~017)
    // ============================================================
    @Override
    public IPage<MembershipAuditLogDto> listAuditLogs(Long accountId, Long userId, int page, int size) {
        IPage<IamMembershipAuditLogDO> pg = auditLogMapper.selectPageByAccountAndUser(
                new Page<>(page, size), accountId, userId);
        return pg.convert(this::toAuditDto);
    }

    @Override
    public List<MembershipTagDto> getMembershipTags(Long membershipId) {
        List<IamMembershipTagDO> tags = tagMapper.listByMembershipId(membershipId);
        if (tags.isEmpty()) return List.of();
        List<Integer> ids = tags.stream().map(IamMembershipTagDO::getTagId).toList();
        Map<Integer, IamMembershipTagDictDO> dict = tagDictMapper.listByIds(ids).stream()
                .collect(Collectors.toMap(IamMembershipTagDictDO::getId, d -> d));
        return ids.stream().map(tid -> {
            IamMembershipTagDictDO d = dict.get(tid);
            return new MembershipTagDto(tid,
                    d == null ? null : d.getCategory(),
                    d == null ? null : d.getTagValue(),
                    d == null ? null : d.getLabel(),
                    d == null ? null : d.getSortOrder());
        }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Integer> setMembershipTags(Long membershipId, SetMembershipTagsRequest req) {
        if (membershipMapper.selectActiveById(membershipId) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "成员关系");
        }
        Set<Integer> finalIds = new LinkedHashSet<>();
        if (req.tagIds() != null && !req.tagIds().isEmpty()) finalIds.addAll(req.tagIds());
        if (req.tags() != null) {
            for (SetMembershipTagsRequest.TagItem item : req.tags()) {
                IamMembershipTagDictDO existing = tagDictMapper.selectByCategoryValue(item.category(), item.tagValue());
                Integer dictId;
                if (existing != null) {
                    dictId = existing.getId();
                } else {
                    IamMembershipTagDictDO dict = new IamMembershipTagDictDO();
                    dict.setCategory(item.category());
                    dict.setTagValue(item.tagValue());
                    dict.setLabel(item.label() == null ? item.tagValue() : item.label());
                    dict.setSortOrder(item.sortOrder() == null ? 0 : item.sortOrder());
                    tagDictMapper.insert(dict);
                    dictId = dict.getId();
                }
                finalIds.add(dictId);
            }
        }
        tagMapper.deleteAllByMembershipId(membershipId);
        for (Integer tid : finalIds) {
            IamMembershipTagDO t = new IamMembershipTagDO();
            t.setMembershipId(membershipId);
            t.setTagId(tid);
            tagMapper.insert(t);
        }
        return new ArrayList<>(finalIds);
    }

    // ============================================================
    // 批量 (MEMB-018~021)
    //
    // P1 事务语义重构：批量方法是 partial success 语义（每行独立成功/失败），
    // 不能用单一 @Transactional 包住整个循环 — 否则任一行把事务标记 rollback-only
    // 会导致整批回滚但响应已报"成功"。现在方法级 NOT_SUPPORTED 挂起外层事务，
    // 每行写入通过 inRowTx 走独立事务（insert + audit 同行原子），行与行互不影响。
    // ============================================================
    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BatchMembersResponse batchImport(Long accountId, BatchImportMembersRequest req) {
        if (accountMapper.selectActiveById(accountId) == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "账户");
        }
        List<BatchMembersResponse.Success> successes = new ArrayList<>();
        List<BatchMembersResponse.Failure> failures = new ArrayList<>();

        for (BatchImportMembersRequest.Item item : req.members()) {
            try {
                // 通过 phone 找 user（phone_hash = sha256(phone)）
                String phoneHash = sha256Hex(item.phone());
                IamUserPhoneDO phone = phoneMapper.selectByPhoneHash(phoneHash);
                if (phone == null) {
                    failures.add(new BatchMembersResponse.Failure(item.phone(), 10611, "手机号未注册"));
                    continue;
                }
                Long userId = phone.getUserId();
                // 找 role
                Long roleId = item.roleId();
                if (roleId == null && item.roleName() != null) {
                    IamAccountRoleDO role = roleMapper.selectByAccountIdAndName(accountId, item.roleName());
                    if (role == null) {
                        failures.add(new BatchMembersResponse.Failure(item.phone(), 10400, "角色不存在"));
                        continue;
                    }
                    roleId = role.getId();
                }
                // 重复检查
                if (membershipMapper.countActiveByAccountUserRole(accountId, userId, roleId) > 0) {
                    failures.add(new BatchMembersResponse.Failure(item.phone(), 10401, "用户已激活该角色"));
                    continue;
                }
                // 创建 PENDING — 逐行独立事务；唯一索引冲突按行失败（10401）
                final Long fRoleId = roleId;
                java.util.concurrent.atomic.AtomicReference<BatchMembersResponse.Success> rowSuccess =
                        new java.util.concurrent.atomic.AtomicReference<>();
                try {
                    inRowTx(() -> {
                        IamMembershipDO m = new IamMembershipDO();
                        m.setId(IdUtils.nextId());
                        m.setAccountId(accountId);
                        m.setUserId(userId);
                        m.setRoleId(fRoleId);
                        m.setStatus("PENDING");
                        m.setInvitedBy(OperatorContext.currentUserId());
                        m.setRemark(item.remark() == null ? "" : item.remark());
                        membershipMapper.insert(m);
                        writeAudit(m, "INVITE", null, snapshotMembership(m), OperatorContext.currentUserId(), "BATCH_IMPORT");
                        rowSuccess.set(new BatchMembersResponse.Success(item.phone(),
                                String.valueOf(userId), String.valueOf(m.getId()), "PENDING"));
                    });
                } catch (DuplicateKeyException e) {
                    failures.add(new BatchMembersResponse.Failure(item.phone(), 10401, "用户已激活该角色"));
                    continue;
                }
                successes.add(rowSuccess.get());
            } catch (Exception e) {
                failures.add(new BatchMembersResponse.Failure(item.phone(), 10900, e.getMessage()));
            }
        }
        return new BatchMembersResponse(successes, failures, successes.size(), failures.size());
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BatchMembersResponse batchRemove(Long accountId, BatchRemoveMembersRequest req) {
        List<BatchMembersResponse.Success> successes = new ArrayList<>();
        List<BatchMembersResponse.Failure> failures = new ArrayList<>();
        for (Long userId : req.userIds()) {
            try {
                IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
                if (row == null) {
                    failures.add(new BatchMembersResponse.Failure(String.valueOf(userId), 10400, "非成员"));
                    continue;
                }
                IamMembershipDO before = cloneSnapshot(row);
                row.setStatus("REMOVED");
                row.setLeftAt(OffsetDateTime.now());
                inRowTx(() -> {
                    membershipMapper.updateById(row);
                    writeAudit(row, "REMOVE", snapshotMembership(before), snapshotMembership(row), OperatorContext.currentUserId(), "BATCH_REMOVE");
                });
                successes.add(new BatchMembersResponse.Success(String.valueOf(userId), String.valueOf(userId),
                        String.valueOf(row.getId()), "REMOVED"));
            } catch (Exception e) {
                failures.add(new BatchMembersResponse.Failure(String.valueOf(userId), 10900, e.getMessage()));
            }
        }
        return new BatchMembersResponse(successes, failures, successes.size(), failures.size());
    }

    @Override
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public BatchMembersResponse batchChangeRole(Long accountId, BatchChangeRoleRequest req) {
        List<BatchMembersResponse.Success> successes = new ArrayList<>();
        List<BatchMembersResponse.Failure> failures = new ArrayList<>();
        IamAccountRoleDO newRole = roleMapper.selectById(req.roleId());
        if (newRole == null || (!newRole.getAccountId().equals(accountId) && !Boolean.TRUE.equals(newRole.getIsSystem()))) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "角色");
        }
        for (Long userId : req.userIds()) {
            try {
                IamMembershipDO row = membershipMapper.selectActiveByAccountAndUser(accountId, userId);
                if (row == null) {
                    failures.add(new BatchMembersResponse.Failure(String.valueOf(userId), 10400, "非成员"));
                    continue;
                }
                IamMembershipDO before = cloneSnapshot(row);
                row.setRoleId(req.roleId());
                inRowTx(() -> {
                    membershipMapper.updateById(row);
                    writeAudit(row, "ROLE_CHANGE", snapshotMembership(before), snapshotMembership(row), OperatorContext.currentUserId(), "BATCH_ROLE_CHANGE");
                });
                successes.add(new BatchMembersResponse.Success(String.valueOf(userId), String.valueOf(userId),
                        String.valueOf(row.getId()), "ACTIVE"));
            } catch (Exception e) {
                failures.add(new BatchMembersResponse.Failure(String.valueOf(userId), 10900, e.getMessage()));
            }
        }
        return new BatchMembersResponse(successes, failures, successes.size(), failures.size());
    }

    @Override
    public List<MembershipDto> batchExport(Long accountId, String status, Long roleId, OffsetDateTime updatedSince) {
        // P0-5 修复：硬上限 5000 行（原 10000 + N+1 user/role 查询 = 大账户 OOM）
        // 实际超过 5000 应走分页导出（cursor + updatedSince 增量），由调用方循环拉取
        IPage<IamMembershipDO> pg = membershipMapper.listForExport(
                new Page<>(1, 5000), accountId, status, roleId, updatedSince);
        List<IamMembershipDO> rows = pg.getRecords();
        if (rows.isEmpty()) return List.of();

        // 批量预加载 user / role，避免 toMembershipDto 内 N+1
        List<Long> userIds = rows.stream().map(IamMembershipDO::getUserId).distinct().toList();
        List<Long> roleIds = rows.stream().map(IamMembershipDO::getRoleId).distinct().toList();
        Map<Long, IamUserDO> userMap = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                    .collect(Collectors.toMap(IamUserDO::getId, u -> u));
        Map<Long, IamAccountRoleDO> roleMap = roleIds.isEmpty() ? Map.of()
                : roleMapper.selectBatchIds(roleIds).stream()
                    .collect(Collectors.toMap(IamAccountRoleDO::getId, r -> r));

        return rows.stream().map(row -> toMembershipDto(row, userMap, roleMap)).toList();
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
    private void writeAudit(IamMembershipDO row, String action,
                            Map<String, Object> before, Map<String, Object> after,
                            long operatorId, String reason) {
        IamMembershipAuditLogDO log = new IamMembershipAuditLogDO();
        log.setMembershipId(row.getId());
        log.setAccountId(row.getAccountId());
        log.setUserId(row.getUserId());
        log.setAction(action);
        log.setBeforeValue(before == null ? "{}" : JsonbTypeHandler.toJson(before));
        log.setAfterValue(after == null ? "{}" : JsonbTypeHandler.toJson(after));
        log.setOperatorId(operatorId);
        log.setReason(reason == null ? "" : reason);
        log.setCreatedAt(OffsetDateTime.now());
        auditLogMapper.insert(log);
    }

    private Map<String, Object> snapshotMembership(IamMembershipDO row) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", row.getId());
        m.put("account_id", row.getAccountId());
        m.put("user_id", row.getUserId());
        m.put("role_id", row.getRoleId());
        m.put("status", row.getStatus());
        m.put("invited_by", row.getInvitedBy());
        m.put("joined_at", row.getJoinedAt() == null ? null : row.getJoinedAt().toInstant().toEpochMilli());
        m.put("left_at", row.getLeftAt() == null ? null : row.getLeftAt().toInstant().toEpochMilli());
        return m;
    }

    private IamMembershipDO cloneSnapshot(IamMembershipDO src) {
        IamMembershipDO c = new IamMembershipDO();
        c.setId(src.getId());
        c.setAccountId(src.getAccountId());
        c.setUserId(src.getUserId());
        c.setRoleId(src.getRoleId());
        c.setStatus(src.getStatus());
        c.setInvitedBy(src.getInvitedBy());
        c.setJoinedAt(src.getJoinedAt());
        c.setLeftAt(src.getLeftAt());
        return c;
    }

    private RoleDto toRoleDto(IamAccountRoleDO row) {
        return new RoleDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getName(),
                row.getDisplayName(),
                row.getIsSystem(),
                row.getSortOrder(),
                0,
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli());
    }

    private InvitationDto toInvitationDto(IamMembershipDO row, Long userId, String roleName) {
        IamUserDO user = userMapper.selectById(userId);
        return new InvitationDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getUserId() == null ? null : String.valueOf(row.getUserId()),
                user == null ? null : user.getNickname(),
                user == null ? null : user.getAvatarUrl(),
                row.getRoleId() == null ? null : String.valueOf(row.getRoleId()),
                roleName,
                row.getInvitedBy() == null ? null : String.valueOf(row.getInvitedBy()),
                row.getRemark(),
                row.getStatus(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli());
    }

    private InvitationDto toInvitationFromMembership(IamMembershipDO row) {
        IamAccountRoleDO role = roleMapper.selectById(row.getRoleId());
        return toInvitationDto(row, row.getUserId(), role == null ? null : role.getName());
    }

    private MembershipDto toMembershipDto(IamMembershipDO row) {
        IamUserDO user = userMapper.selectById(row.getUserId());
        IamAccountRoleDO role = roleMapper.selectById(row.getRoleId());
        List<MembershipDto.TagDto> tags = tagMapper.listByMembershipId(row.getId()).stream()
                .map(t -> new MembershipDto.TagDto(t.getTagId() == null ? null : t.getTagId().intValue(), null))
                .toList();
        return new MembershipDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getUserId() == null ? null : String.valueOf(row.getUserId()),
                user == null ? null : user.getNickname(),
                user == null ? null : user.getAvatarUrl(),
                row.getRoleId() == null ? null : String.valueOf(row.getRoleId()),
                role == null ? null : role.getName(),
                row.getStatus(),
                row.getJoinedAt() == null ? null : row.getJoinedAt().toInstant().toEpochMilli(),
                row.getLeftAt() == null ? null : row.getLeftAt().toInstant().toEpochMilli(),
                row.getInvitedBy() == null ? null : String.valueOf(row.getInvitedBy()),
                row.getRemark(),
                tags);
    }

    /**
     * 批量预加载版本 — 避免 N+1（P1-1 修复）。tags 仍按行查（批量加载需 IN 查询 + 内存分组，简化暂留单行）。
     */
    private MembershipDto toMembershipDto(IamMembershipDO row,
                                          Map<Long, IamUserDO> userMap,
                                          Map<Long, IamAccountRoleDO> roleMap) {
        IamUserDO user = userMap.get(row.getUserId());
        IamAccountRoleDO role = roleMap.get(row.getRoleId());
        List<MembershipDto.TagDto> tags = tagMapper.listByMembershipId(row.getId()).stream()
                .map(t -> new MembershipDto.TagDto(t.getTagId() == null ? null : t.getTagId().intValue(), null))
                .toList();
        return new MembershipDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getUserId() == null ? null : String.valueOf(row.getUserId()),
                user == null ? null : user.getNickname(),
                user == null ? null : user.getAvatarUrl(),
                row.getRoleId() == null ? null : String.valueOf(row.getRoleId()),
                role == null ? null : role.getName(),
                row.getStatus(),
                row.getJoinedAt() == null ? null : row.getJoinedAt().toInstant().toEpochMilli(),
                row.getLeftAt() == null ? null : row.getLeftAt().toInstant().toEpochMilli(),
                row.getInvitedBy() == null ? null : String.valueOf(row.getInvitedBy()),
                row.getRemark(),
                tags);
    }

    private MembershipAuditLogDto toAuditDto(IamMembershipAuditLogDO row) {
        return new MembershipAuditLogDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getMembershipId() == null ? null : String.valueOf(row.getMembershipId()),
                row.getAccountId() == null ? null : String.valueOf(row.getAccountId()),
                row.getUserId() == null ? null : String.valueOf(row.getUserId()),
                row.getAction(),
                parseJsonMap(row.getBeforeValue()),
                parseJsonMap(row.getAfterValue()),
                row.getOperatorId() == null ? null : String.valueOf(row.getOperatorId()),
                row.getReason(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli());
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (!StringUtils.hasText(json) || "{}".equals(json.trim())) return Map.of();
        try {
            return MAPPER.readValue(json, MAP_TYPE);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static String sha256Hex(String input) {
        if (input == null) return null;
        try {
            byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(input.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
