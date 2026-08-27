package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamEnterpriseAttrDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IamEnterpriseAttrMapper extends BaseMapper<IamEnterpriseAttrDO> {

    @Select("SELECT * FROM iami_enterprise_attr WHERE account_id = #{accountId}")
    IamEnterpriseAttrDO selectByAccountId(Long accountId);
}
