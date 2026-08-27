package fun.commons.iam4j.identity.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import fun.commons.iam4j.identity.context.OperatorContext;
import fun.commons.iam4j.identity.dto.*;
import fun.commons.iam4j.identity.entity.IamPlatformAuditLogDO;
import fun.commons.iam4j.identity.entity.IamPlatformDO;
import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import fun.commons.iam4j.identity.mapper.IamPlatformAuditLogMapper;
import fun.commons.iam4j.identity.mapper.IamPlatformMapper;
import fun.commons.iam4j.identity.service.IamPlatformService;
import fun.commons.iam4j.identity.util.IdUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * PLAT-001~007 业务实现 — admin 操作全部写审计 + 状态切换校验幂等。
 * <p>操作者上下文：{@link OperatorContext#currentUserId()} / {@link OperatorContext#currentIp()}
 * 由调用方 controller 接入 {@code @RequiresToken} 后注入 token 上下文；无 token 兜底 0L / "unknown"。
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class IamPlatformServiceImpl implements IamPlatformService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final IamPlatformMapper platformMapper;
    private final IamPlatformAuditLogMapper auditLogMapper;

    // ============================================================
    // PLAT-001 业务侧：列活跃平台
    // ============================================================
    @Override
    public List<PlatformDto> listActivePlatforms() {
        List<IamPlatformDO> rows = platformMapper.selectList(new LambdaQueryWrapper<IamPlatformDO>()
                .eq(IamPlatformDO::getIsActive, true)
                .eq(IamPlatformDO::getIsDeleted, false)
                .orderByAsc(IamPlatformDO::getSortOrder)
                .orderByAsc(IamPlatformDO::getId));
        return rows.stream().map(this::toPlatformDto).toList();
    }

    // ============================================================
    // PLAT-002 业务侧：按 platformType 查
    // ============================================================
    @Override
    public PlatformDto getByType(String platformType) {
        IamPlatformDO row = platformMapper.selectByType(platformType);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "平台");
        }
        return toPlatformDto(row);
    }

    // ============================================================
    // PLAT-003 管理侧：分页 + 过滤
    // ============================================================
    @Override
    public IPage<PlatformAdminDto> adminList(PlatformListQuery q) {
        int page = q.page() == null ? 1 : q.page();
        int size = q.size() == null ? 20 : q.size();
        IPage<IamPlatformDO> pg = platformMapper.selectAdminPage(
                new Page<>(page, size), q.keyword(), q.status());
        return pg.convert(this::toPlatformAdminDto);
    }

    // ============================================================
    // PLAT-004 管理侧：创建
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformAdminDto create(CreatePlatformRequest req) {
        if (platformMapper.selectByType(req.platformType()) != null) {
            throw new IamBizException(ErrorCode.UNIQUE_CONFLICT, "平台标识");
        }

        IamPlatformDO row = new IamPlatformDO();
        long id = IdUtils.nextId();
        row.setId(id);
        row.setPlatformType(req.platformType());
        row.setPlatformName(req.platformName());
        row.setIconUrl(req.iconUrl() == null ? "" : req.iconUrl());
        row.setBindCountLimit(req.bindCountLimit() == null ? 1 : req.bindCountLimit());
        row.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        row.setIsActive(true);
        row.setPlatformExtJson(JsonbTypeHandler.toJson(req.platformExt()));
        row.setRemark(req.remark() == null ? "" : req.remark());
        row.setCreatedBy(OperatorContext.currentUserId());
        row.setUpdatedBy(OperatorContext.currentUserId());
        platformMapper.insert(row);

        writeAudit(id, "CREATE", null, row);
        return toPlatformAdminDto(row);
    }

    // ============================================================
    // PLAT-005 管理侧：部分更新
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformAdminDto update(String platformId, UpdatePlatformRequest req) {
        long id = parseId(platformId);
        IamPlatformDO row = platformMapper.selectActiveById(id);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "平台");
        }
        IamPlatformDO before = cloneSnapshot(row);

        if (StringUtils.hasText(req.platformName())) row.setPlatformName(req.platformName());
        if (req.iconUrl() != null) row.setIconUrl(req.iconUrl());
        if (req.bindCountLimit() != null) row.setBindCountLimit(req.bindCountLimit());
        if (req.sortOrder() != null) row.setSortOrder(req.sortOrder());
        if (req.platformExt() != null) row.setPlatformExtJson(JsonbTypeHandler.toJson(req.platformExt()));
        if (req.remark() != null) row.setRemark(req.remark());
        row.setUpdatedBy(OperatorContext.currentUserId());
        platformMapper.updateById(row);

        writeAudit(id, "UPDATE", before, row);
        return toPlatformAdminDto(row);
    }

    // ============================================================
    // PLAT-006 管理侧：上下架
    // ============================================================
    @Override
    @Transactional(rollbackFor = Exception.class)
    public PlatformAdminDto changeStatus(String platformId, ChangePlatformStatusRequest req) {
        long id = parseId(platformId);
        IamPlatformDO row = platformMapper.selectActiveById(id);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "平台");
        }
        boolean currentlyActive = Boolean.TRUE.equals(row.getIsActive());
        boolean wantActive = "ACTIVATE".equalsIgnoreCase(req.action());

        if (wantActive && currentlyActive) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "平台已上架");
        }
        if (!wantActive && !currentlyActive) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "平台已下架");
        }

        IamPlatformDO before = cloneSnapshot(row);
        row.setIsActive(wantActive);
        row.setUpdatedBy(OperatorContext.currentUserId());
        platformMapper.updateById(row);

        writeAudit(id, wantActive ? "ACTIVATE" : "DEACTIVATE", before, row);
        return toPlatformAdminDto(row);
    }

    // ============================================================
    // PLAT-007 管理侧：审计分页
    // ============================================================
    @Override
    public IPage<PlatformAuditLogDto> listAuditLogs(PlatformAuditLogQuery q) {
        int page = q.page() == null ? 1 : q.page();
        int size = q.size() == null ? 20 : q.size();
        IPage<IamPlatformAuditLogDO> pg = auditLogMapper.selectAuditByPlatformId(
                new Page<>(page, size), q.platformId());
        return pg.convert(this::toAuditLogDto);
    }

    // ============================================================
    // helpers
    // ============================================================
    private void writeAudit(long platformId, String action, IamPlatformDO before, IamPlatformDO after) {
        IamPlatformAuditLogDO log = new IamPlatformAuditLogDO();
        log.setPlatformId(platformId);
        log.setAction(action);
        log.setBeforeValue(before == null ? "{}" : snapshotJson(before));
        log.setAfterValue(after == null ? "{}" : snapshotJson(after));
        log.setOperatorId(OperatorContext.currentUserId());
        log.setOperatorIp(OperatorContext.currentIp());
        log.setCreatedAt(OffsetDateTime.now());
        auditLogMapper.insert(log);
    }

    /** 平台快照 JSON — platformExt 明文替换为摘要防 OAuth 配置泄漏 */
    private String snapshotJson(IamPlatformDO row) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", row.getId());
        map.put("platform_type", row.getPlatformType());
        map.put("platform_name", row.getPlatformName());
        map.put("icon_url", row.getIconUrl());
        map.put("bind_count_limit", row.getBindCountLimit());
        map.put("sort_order", row.getSortOrder());
        map.put("is_active", row.getIsActive());
        map.put("platform_ext_summary", platformExtSummary(row.getPlatformExtJson()));
        map.put("remark", row.getRemark());
        map.put("created_by", row.getCreatedBy());
        map.put("updated_by", row.getUpdatedBy());
        try {
            return MAPPER.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> platformExtSummary(String platformExtJson) {
        Map<String, Object> s = new LinkedHashMap<>();
        boolean has = StringUtils.hasText(platformExtJson) && !"{}".equals(platformExtJson.trim());
        s.put("has_platform_ext", has);
        s.put("platform_ext_size", has ? platformExtJson.getBytes().length : 0);
        return s;
    }

    private PlatformDto toPlatformDto(IamPlatformDO row) {
        return new PlatformDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getPlatformType(),
                row.getPlatformName(),
                row.getIconUrl(),
                row.getBindCountLimit(),
                row.getSortOrder(),
                row.getIsActive(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().toInstant().toEpochMilli()
        );
    }

    private PlatformAdminDto toPlatformAdminDto(IamPlatformDO row) {
        Map<String, Object> ext = platformExtSummary(row.getPlatformExtJson());
        return new PlatformAdminDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getPlatformType(),
                row.getPlatformName(),
                row.getIconUrl(),
                row.getBindCountLimit(),
                row.getSortOrder(),
                row.getIsActive(),
                (Boolean) ext.get("has_platform_ext"),
                (Integer) ext.get("platform_ext_size"),
                row.getRemark(),
                row.getCreatedBy() == null ? null : String.valueOf(row.getCreatedBy()),
                row.getUpdatedBy() == null ? null : String.valueOf(row.getUpdatedBy()),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toInstant().toEpochMilli(),
                row.getUpdatedAt() == null ? null : row.getUpdatedAt().toInstant().toEpochMilli()
        );
    }

    private PlatformAuditLogDto toAuditLogDto(IamPlatformAuditLogDO row) {
        return new PlatformAuditLogDto(
                row.getId() == null ? null : String.valueOf(row.getId()),
                row.getPlatformId() == null ? null : String.valueOf(row.getPlatformId()),
                row.getAction(),
                parseJsonMap(row.getBeforeValue()),
                parseJsonMap(row.getAfterValue()),
                row.getOperatorId() == null ? null : String.valueOf(row.getOperatorId()),
                row.getOperatorIp(),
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

    private IamPlatformDO cloneSnapshot(IamPlatformDO src) {
        IamPlatformDO copy = new IamPlatformDO();
        copy.setId(src.getId());
        copy.setPlatformType(src.getPlatformType());
        copy.setPlatformName(src.getPlatformName());
        copy.setIconUrl(src.getIconUrl());
        copy.setBindCountLimit(src.getBindCountLimit());
        copy.setSortOrder(src.getSortOrder());
        copy.setIsActive(src.getIsActive());
        copy.setPlatformExtJson(src.getPlatformExtJson());
        copy.setRemark(src.getRemark());
        copy.setCreatedBy(src.getCreatedBy());
        copy.setUpdatedBy(src.getUpdatedBy());
        copy.setCreatedAt(src.getCreatedAt());
        copy.setUpdatedAt(src.getUpdatedAt());
        return copy;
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
