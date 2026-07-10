package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/** 成员标签字典 — iami_membership_tag_dict（id SERIAL int4） */
@Getter
@Setter
@TableName(value = "iami_membership_tag_dict", autoResultMap = true)
public class IamMembershipTagDictDO {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private String category;
    private String tagValue;
    private String label;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
}
