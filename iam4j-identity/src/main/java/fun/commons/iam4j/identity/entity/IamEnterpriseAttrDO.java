package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 企业属性 — iami_enterprise_attr（PK=account_id，1:1 扩展）。
 * <p>无 is_deleted 字段（生命周期跟主账户走）。
 */
@Getter
@Setter
@TableName(value = "iami_enterprise_attr", autoResultMap = true)
public class IamEnterpriseAttrDO {

    @TableId(type = IdType.INPUT)  // PK=FK，由调用方赋 accountId
    private Long accountId;
    private String name;
    private String industry;
    private String province;
    private String city;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
