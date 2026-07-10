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
@TableName(value = "iami_platform", autoResultMap = true)
public class IamPlatformDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String platformType;
    private String platformName;
    private String iconUrl;
    private Integer bindCountLimit;
    private Integer sortOrder;
    private Boolean isActive;

    @TableField(value = "platform_ext", typeHandler = JsonbTypeHandler.class)
    private String platformExtJson;

    private String remark;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
    private Long createdBy;
    private Long updatedBy;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}