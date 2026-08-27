package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IamUserMapper extends BaseMapper<IamUserDO> {
}