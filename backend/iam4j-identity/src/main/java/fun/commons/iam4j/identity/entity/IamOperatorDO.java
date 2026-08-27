package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 控制台操作员凭证 — 对应 iami_operator。
 *
 * <p>{@code keyHash} 只存 SHA-256 明文摘要；{@code roles} 是服务端固定的
 * 角色 CSV（登录请求不再接受客户端自报）；签发 token 时 {@code uid} claim
 * 写入 {@link #getId()}，审计链路（OperatorContext / @Auditable）自动归因。
 */
@Getter
@Setter
@TableName("iami_operator")
public class IamOperatorDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String keyHash;
    private String roles;
    private String status;
    private OffsetDateTime lastLoginAt;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
