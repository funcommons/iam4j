package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/**
 * 账户标签关系 — iami_account_tag。
 * <p>UNIQUE (account_id, tag_id)，同一账户同一标签只挂一次。
 */
@Getter
@Setter
@TableName(value = "iami_account_tag", autoResultMap = true)
public class IamAccountTagDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accountId;
    private Integer tagId;
    private OffsetDateTime createdAt;
}
