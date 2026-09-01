package fun.commons.iam4j.identity.service.impl;

import fun.commons.iam4j.identity.dto.ErrorCode;
import fun.commons.iam4j.identity.dto.PlatformCredentialDto;
import fun.commons.iam4j.identity.entity.IamPlatformCredentialDO;
import fun.commons.iam4j.identity.exception.IamBizException;
import fun.commons.iam4j.identity.mapper.IamPlatformCredentialMapper;
import fun.commons.framework4j.sensitive.util.AesGcmCryptoUtil;
import fun.commons.iam4j.identity.kms.KmsClient;
import fun.commons.iam4j.identity.service.IamPlatformCredentialService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
public class IamPlatformCredentialServiceImpl implements IamPlatformCredentialService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final IamPlatformCredentialMapper credentialMapper;
    private final KmsClient kmsClient;

    public IamPlatformCredentialServiceImpl(IamPlatformCredentialMapper credentialMapper, KmsClient kmsClient) {
        this.credentialMapper = credentialMapper;
        this.kmsClient = kmsClient;
    }

    @Override
    public PlatformCredentialDto issue(Long platformId, PlatformCredentialDto.IssueRequest req, long operatorId) {
        if (credentialMapper.selectActiveByPlatform(platformId) != null) {
            // 一平台仅一张 ACTIVE：强制走轮换，避免旧凭证被静默覆盖
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "platform credential");
        }
        IamPlatformCredentialDO row = new IamPlatformCredentialDO();
        row.setPlatformId(platformId);
        row.setAccessKey("pk_" + randomHex(12));
        String secret = "sk_" + randomHex(24);
        row.setSecretHash(sha256Hex(secret));
        row.setSecretEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), secret)
                .getBytes(StandardCharsets.UTF_8));
        row.setScopes(normalizeScopes(req.scopes()));
        row.setCallbackDomains(req.callbackDomains() == null ? "" : req.callbackDomains().trim());
        row.setStatus(IamPlatformCredentialDO.STATUS_ACTIVE);
        row.setCreatedBy(operatorId);
        credentialMapper.insert(row);
        log.info("[platform-cred] issued platform={} credential={} by={}", platformId, row.getId(), operatorId);
        return toDto(row, secret);
    }

    @Override
    public PlatformCredentialDto rotate(Long credentialId, long operatorId) {
        IamPlatformCredentialDO old = mustGetActive(credentialId);
        String secret = "sk_" + randomHex(24);

        IamPlatformCredentialDO created = new IamPlatformCredentialDO();
        created.setPlatformId(old.getPlatformId());
        created.setAccessKey("pk_" + randomHex(12));
        created.setSecretHash(sha256Hex(secret));
        created.setSecretEncrypted(AesGcmCryptoUtil.encrypt(kmsClient.getAesKey(), secret)
                .getBytes(StandardCharsets.UTF_8));
        created.setScopes(old.getScopes());
        created.setCallbackDomains(old.getCallbackDomains());
        created.setStatus(IamPlatformCredentialDO.STATUS_ACTIVE);
        created.setRotatedFromId(old.getId());
        created.setLastRotatedAt(OffsetDateTime.now());
        created.setCreatedBy(operatorId);

        old.setStatus(IamPlatformCredentialDO.STATUS_REVOKED);
        credentialMapper.updateById(old);
        credentialMapper.insert(created);
        log.info("[platform-cred] rotated platform={} old={} new={} by={}",
                old.getPlatformId(), old.getId(), created.getId(), operatorId);
        return toDto(created, secret);
    }

    @Override
    public PlatformCredentialDto revoke(Long credentialId, long operatorId) {
        IamPlatformCredentialDO row = credentialMapper.selectById(credentialId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "credential");
        }
        if (!IamPlatformCredentialDO.STATUS_ACTIVE.equals(row.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "credential");
        }
        row.setStatus(IamPlatformCredentialDO.STATUS_REVOKED);
        row.setLastRotatedAt(OffsetDateTime.now());
        credentialMapper.updateById(row);
        log.info("[platform-cred] revoked credential={} by={}", credentialId, operatorId);
        return toDto(row, null);
    }

    @Override
    public List<PlatformCredentialDto> listByPlatform(Long platformId) {
        return credentialMapper.listByPlatform(platformId).stream()
                .map(row -> toDto(row, null)).toList();
    }

    // ---- helpers ----

    private IamPlatformCredentialDO mustGetActive(Long credentialId) {
        IamPlatformCredentialDO row = credentialMapper.selectById(credentialId);
        if (row == null) {
            throw new IamBizException(ErrorCode.NOT_FOUND, "credential");
        }
        if (!IamPlatformCredentialDO.STATUS_ACTIVE.equals(row.getStatus())) {
            throw new IamBizException(ErrorCode.STATE_CONFLICT, "credential");
        }
        return row;
    }

    /** scopes 去空白、去重、保序；空串归一为 read */
    private static String normalizeScopes(String scopes) {
        if (scopes == null || scopes.isBlank()) return "read";
        StringBuilder out = new StringBuilder();
        for (String s : scopes.split(",")) {
            String t = s.trim();
            if (t.isEmpty()) continue;
            if (out.length() > 0) out.append(',');
            out.append(t);
        }
        return out.length() == 0 ? "read" : out.toString();
    }

    private static String randomHex(int bytes) {
        byte[] buf = new byte[bytes];
        RANDOM.nextBytes(buf);
        return HexFormat.of().formatHex(buf);
    }

    static String sha256Hex(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static PlatformCredentialDto toDto(IamPlatformCredentialDO row, String secretOnce) {
        return new PlatformCredentialDto(
                row.getId(), row.getPlatformId(), row.getAccessKey(), secretOnce,
                row.getScopes(), row.getCallbackDomains(), row.getStatus(),
                row.getRotatedFromId(),
                row.getLastRotatedAt() == null ? null : row.getLastRotatedAt().toString(),
                row.getCreatedAt() == null ? null : row.getCreatedAt().toString());
    }
}
