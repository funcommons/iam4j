package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户标签字典 — iami_account_tag_dict（id SERIAL int4，不是 bigserial）。
 */
@Getter
@Setter
@TableName(value = "iami_account_tag_dict", autoResultMap = true)
public class IamAccountTagDictDO {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private String category;
    private String tagValue;
    private String label;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
}
