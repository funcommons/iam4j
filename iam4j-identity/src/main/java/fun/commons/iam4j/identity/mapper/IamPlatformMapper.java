package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamPlatformDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IamPlatformMapper extends BaseMapper<IamPlatformDO> {

    @Select("SELECT * FROM iami_platform WHERE platform_type = #{platformType} AND is_active = TRUE AND is_deleted = FALSE LIMIT 1")
    IamPlatformDO selectActiveByType(String platformType);
}