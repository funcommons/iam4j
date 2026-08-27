package fun.commons.iam4j.identity.entity;

import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;
import java.util.Map;

@Getter
@Setter
@TableName(value = "iami_user", autoResultMap = true)
public class IamUserDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String nickname;
    private String avatarUrl;
    private String status;
    private Long defaultAccountId;

    @TableField(value = "attributes", typeHandler = JsonbTypeHandler.class)
    private String attributesJson;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}