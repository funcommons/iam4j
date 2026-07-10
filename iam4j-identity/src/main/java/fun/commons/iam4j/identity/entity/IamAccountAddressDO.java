package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户收件地址 — 对应 iami_account_address。
 * <p>uk_address_default PARTIAL UNIQUE 约束保证每账户至多一个 is_default=true 行。
 */
@Getter
@Setter
@TableName(value = "iami_account_address", autoResultMap = true)
public class IamAccountAddressDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long accountId;
    private String province;
    private String city;
    private String district;
    private String street;
    private String detail;
    private String postalCode;
    private String coordinate;
    private String recipient;
    private String contactPhone;
    private Boolean isDefault;
    private OffsetDateTime createdAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}
