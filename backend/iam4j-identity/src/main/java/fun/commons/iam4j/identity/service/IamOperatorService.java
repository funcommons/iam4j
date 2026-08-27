package fun.commons.iam4j.identity.service;

import fun.commons.iam4j.identity.properties.IamAuthProperties;

import java.util.Optional;

/**
 * 控制台操作员凭证服务 — 一人一凭证、服务端固定角色集、审计归因。
 */
public interface IamOperatorService {

    /** 认证成功后的操作员视图（roles 已从 CSV 解析为列表） */
    record AuthenticatedOperator(long id, String name, java.util.List<String> roles) {}

    /**
     * 校验明文 key 并返回操作员。
     *
     * @throws fun.commons.iam4j.identity.exception.IamBizException
     *         key 无效抛 10204；凭证已停用抛 {@link fun.commons.iam4j.identity.dto.ErrorCode#STATE_CONFLICT}
     */
    AuthenticatedOperator authenticate(String rawKey);

    /** 登录成功后回写 last_login_at（失败仅记日志，不影响签发） */
    void markLogin(long operatorId);

    /**
     * 按 iam4j.auth 配置播种/刷新操作员凭证（幂等，按 SHA-256 去重）：
     * operators 列表每行 insert-or-refresh，旧版单 operator-key 播种为
     * console-admin（固定全量角色）。表缺失等异常只告警不阻断启动，
     * 避免未执行 V7 迁移的既有部署升级库版本后无法起服。
     */
    void seedFromConfig();

    /** 归一化角色集：非法值忽略，全空默认 PLATFORM_ADMIN */
    static java.util.List<String> normalizeRoles(java.util.List<String> requested) {
        var out = new java.util.LinkedHashSet<String>();
        if (requested != null) {
            for (String r : requested) {
                if (r != null && IamAuthProperties.ALLOWED_ROLES.contains(r)) out.add(r);
            }
        }
        if (out.isEmpty()) out.add("PLATFORM_ADMIN");
        return new java.util.ArrayList<>(out);
    }
}
