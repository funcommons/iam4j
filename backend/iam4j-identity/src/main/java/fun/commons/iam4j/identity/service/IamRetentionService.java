package fun.commons.iam4j.identity.service;

import fun.commons.iam4j.identity.properties.IamRetentionProperties;

/**
 * 数据留存服务（P2-3）— 注销用户 PII 匿名化。
 *
 * <p>匿名化语义（对齐 GDPR/个保法删除权 + Cognito/Auth0 内置能力）：
 * <ul>
 *   <li>nickname → "已注销用户"，avatar_url → ""（保留行以维持外键/审计引用完整性）</li>
 *   <li>物理删除手机/邮箱/三方绑定行（加密 PII 与外部身份关联不留存）</li>
 *   <li>刷新 updated_at → 同一用户不会被重复命中（幂等）</li>
 * </ul>
 */
public interface IamRetentionService {

    /**
     * 匿名化「注销满 N 天」的用户。
     *
     * @return 本次处理条数
     * @throws fun.commons.iam4j.identity.exception.IamBizException
     *         未启用（iam4j.retention.enabled=false）时抛 STATE_CONFLICT
     */
    int anonymizeExpiredCancelledUsers();
}
