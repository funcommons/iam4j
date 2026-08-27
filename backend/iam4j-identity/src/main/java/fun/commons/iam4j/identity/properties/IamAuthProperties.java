package fun.commons.iam4j.identity.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 控制台操作员认证配置 — prefix {@code iam4j.auth}。
 *
 * <p>操作员凭证有两个播种来源（可叠加，等价 key 以先存在者为准）：
 * <ul>
 *   <li>{@code operator-key}：旧版单密钥（通常来自 env {@code IAM4J_OPERATOR_KEY}），
 *       播种为 console-admin、固定全量角色 — 兼容既有部署与本地 e2e；</li>
 *   <li>{@code operators}：多操作员列表 {name, key, roles}，每项服务端固定角色集，
 *       生产推荐用 env 注入真实密钥后在此维护名单。</li>
 * </ul>
 * 登录请求体不再包含 roles 字段（保留也仅被 Jackson 忽略）。
 */
@Data
@ConfigurationProperties(prefix = "iam4j.auth")
public class IamAuthProperties {

    /** 操作员角色词表（与各 Controller @RequiresToken anyRole 对齐） */
    public static final Set<String> ALLOWED_ROLES = Set.of("SUPER_ADMIN", "PLATFORM_ADMIN", "ACCOUNT_ADMIN");

    private String operatorKey = "";

    /** 多操作员播种名单（存储侧只落 SHA-256） */
    private List<OperatorSeed> operators = new ArrayList<>();

    @Data
    public static class OperatorSeed {
        private String name;
        private String key;
        /** 该操作员的固定角色集；非法值忽略，全空默认 PLATFORM_ADMIN */
        private List<String> roles = new ArrayList<>();
    }
}
