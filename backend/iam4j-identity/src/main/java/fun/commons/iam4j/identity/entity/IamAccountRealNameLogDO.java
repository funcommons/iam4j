package fun.commons.iam4j.identity.entity;

import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户实名记录 — iami_account_real_name_log（每次提交存一行快照）。
 * <p>process_data JSONB 存脱敏后的版本快照。
 */
@Getter
@Setter
@TableName(value = "iami_account_real_name_log", autoResultMap = true)
public class IamAccountRealNameLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private Integer version;
    private OffsetDateTime verifiedAt;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String processData;
}
