package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName(value = "iami_user_phone", autoResultMap = true)
public class IamUserPhoneDO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Long userId;
    private String phoneHash;

    private byte[] phoneEncrypted;

    private Boolean isPrimary;
    private OffsetDateTime createdAt;

    @TableLogic(value = "false", delval = "true")
    @TableField(select = false)
    private Boolean isDeleted;
}