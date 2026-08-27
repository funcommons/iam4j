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
@TableName(value = "iami_account", autoResultMap = true)
public class IamAccountDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private String name;
    private String type;
    private String status;

    @TableField(value = "attributes", typeHandler = JsonbTypeHandler.class)
    private String attributesJson;

    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}