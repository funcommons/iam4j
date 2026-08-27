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
@TableName(value = "iami_user_third_party_bind", autoResultMap = true)
public class IamUserThirdPartyBindDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long userId;
    private Long platformId;
    private String thirdPartyUid;
    private String thirdPartyUnionid;
    private String nickname;
    private String avatarUrl;

    @TableField(value = "extra", typeHandler = JsonbTypeHandler.class)
    private String extraJson;

    private OffsetDateTime boundAt;
    private OffsetDateTime unboundAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}