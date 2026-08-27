package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName("iami_user_tag")
public class IamUserTagDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Integer tagId;
    private OffsetDateTime createdAt;
}