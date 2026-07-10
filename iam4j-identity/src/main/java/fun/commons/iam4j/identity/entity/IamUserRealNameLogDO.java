package fun.commons.iam4j.identity.entity;

import fun.commons.iam4j.identity.handler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

/** 用户实名记录 — iami_user_real_name_log（REAL-003 列表用） */
@Getter
@Setter
@TableName(value = "iami_user_real_name_log", autoResultMap = true)
public class IamUserRealNameLogDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private OffsetDateTime verifiedAt;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String processData;
}
