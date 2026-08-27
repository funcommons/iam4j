package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName("iami_user_tag_dict")
public class IamUserTagDictDO {

    @TableId(type = IdType.AUTO)
    private Integer id;
    private String category;
    private String tagValue;
    private String label;
    private Integer sortOrder;
    private OffsetDateTime createdAt;
}