package fun.commons.iam4j.identity.service.impl;

import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.entity.IamOperatorDO;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.IamOperatorMapper;
import fun.commons.iam4j.identity.properties.IamAuthProperties;
import fun.commons.iam4j.identity.service.IamOperatorService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class IamOperatorServiceImpl implements IamOperatorService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_DISABLED = "DISABLED";

    private final IamOperatorMapper operatorMapper;
    private final IamAuthProperties authProperties;

    public IamOperatorServiceImpl(IamOperatorMapper operatorMapper, IamAuthProperties authProperties) {
        this.operatorMapper = operatorMapper;
        this.authProperties = authProperties;
    }

    @Override
    public AuthenticatedOperator authenticate(String rawKey) {
        if (rawKey == null || rawKey.isBlank()) {
            throw new IamBizException(10204, "操作员密钥无效");
        }
        IamOperatorDO op = operatorMapper.selectByKeyHash(sha256Hex(rawKey));
        if (op == null) {
            throw new IamBizException(10204, "操作员密钥无效");
        }
        if (!STATUS_ACTIVE.equals(op.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "operator");
        }
        markLogin(op.getId());
        return new AuthenticatedOperator(op.getId(), op.getName(),
                IamOperatorService.normalizeRoles(splitCsv(op.getRoles())));
    }

    @Override
    public void markLogin(long operatorId) {
        try {
            operatorMapper.markLogin(operatorId, OffsetDateTime.now());
        } catch (RuntimeException e) {
            log.warn("[iam4j-identity] markLogin failed for operator {}: {}", operatorId, e.getMessage());
        }
    }

    @Override
    public void seedFromConfig() {
        try {
            doSeed();
        } catch (RuntimeException e) {
            // 未执行 V7 迁移的既有部署（操作员表缺失）不阻断启动，登录时报错更直观
            log.warn("[iam4j-identity] operator seeding skipped: {} — run migration V7__operator_accounts.sql", e.getMessage());
        }
    }

    private void doSeed() {
        int inserted = 0;
        int refreshed = 0;

        for (IamAuthProperties.OperatorSeed seed : authProperties.getOperators()) {
            if (seed.getKey() == null || seed.getKey().isBlank()) continue;
            String hash = sha256Hex(seed.getKey());
            String roles = String.join(",", IamOperatorService.normalizeRoles(seed.getRoles()));
            String name = seed.getName() == null || seed.getName().isBlank() ? "operator" : seed.getName();

            IamOperatorDO existing = operatorMapper.selectByKeyHash(hash);
            if (existing == null) {
                IamOperatorDO row = new IamOperatorDO();
                row.setName(name);
                row.setKeyHash(hash);
                row.setRoles(roles);
                row.setStatus(STATUS_ACTIVE);
                operatorMapper.insert(row);
                inserted++;
            } else {
                // 配置是名录来源：刷新名称与角色集，但不覆盖人工停用状态
                if (!name.equals(existing.getName()) || !roles.equals(existing.getRoles())) {
                    existing.setName(name);
                    existing.setRoles(roles);
                    operatorMapper.updateById(existing);
                    refreshed++;
                }
            }
        }

        // 旧版单密钥兼容播种：console-admin 固定全量角色（等价 key 以已存在行为准）
        String legacyKey = authProperties.getOperatorKey();
        if (legacyKey != null && !legacyKey.isBlank()) {
            String hash = sha256Hex(legacyKey);
            if (operatorMapper.selectByKeyHash(hash) == null) {
                IamOperatorDO row = new IamOperatorDO();
                row.setName("console-admin");
                row.setKeyHash(hash);
                row.setRoles(String.join(",", IamOperatorService.normalizeRoles(
                        Arrays.asList("SUPER_ADMIN", "PLATFORM_ADMIN", "ACCOUNT_ADMIN"))));
                row.setStatus(STATUS_ACTIVE);
                operatorMapper.insert(row);
                inserted++;
            }
        }
        log.info("[iam4j-identity] operators seeded: {} inserted, {} refreshed", inserted, refreshed);
    }

    private static List<String> splitCsv(String csv) {
        return Optional.ofNullable(csv).map(s -> Arrays.stream(s.split(","))
                .map(String::trim).filter(x -> !x.isEmpty()).toList()).orElse(List.of());
    }

    static String sha256Hex(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
