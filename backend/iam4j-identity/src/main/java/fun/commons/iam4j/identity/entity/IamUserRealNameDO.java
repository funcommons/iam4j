package fun.commons.iam4j.identity.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@TableName(value = "iami_user_real_name", autoResultMap = true)
public class IamUserRealNameDO {

    @TableId(type = IdType.INPUT)
    private Long userId;
    private String realName;
    private String idType;
    private String idNoHash;

    private byte[] idNoEncrypted;

    private OffsetDateTime verifiedAt;
}