package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamPlatformCredentialDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamPlatformCredentialMapper extends BaseMapper<IamPlatformCredentialDO> {

    default IamPlatformCredentialDO selectActiveByAccessKey(String accessKey) {
        return selectOne(new LambdaQueryWrapper<IamPlatformCredentialDO>()
                .eq(IamPlatformCredentialDO::getAccessKey, accessKey)
                .eq(IamPlatformCredentialDO::getStatus, IamPlatformCredentialDO.STATUS_ACTIVE)
                .last("LIMIT 1"));
    }

    default IamPlatformCredentialDO selectActiveByPlatform(Long platformId) {
        return selectOne(new LambdaQueryWrapper<IamPlatformCredentialDO>()
                .eq(IamPlatformCredentialDO::getPlatformId, platformId)
                .eq(IamPlatformCredentialDO::getStatus, IamPlatformCredentialDO.STATUS_ACTIVE)
                .last("LIMIT 1"));
    }

    default List<IamPlatformCredentialDO> listByPlatform(Long platformId) {
        return selectList(new LambdaQueryWrapper<IamPlatformCredentialDO>()
                .eq(IamPlatformCredentialDO::getPlatformId, platformId)
                .orderByDesc(IamPlatformCredentialDO::getCreatedAt));
    }
}
