package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/** 成员标签关系 — iami_membership_tag */
@Getter
@Setter
@TableName(value = "iami_membership_tag", autoResultMap = true)
public class IamMembershipTagDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long membershipId;
    private Integer tagId;
    private OffsetDateTime createdAt;
}
