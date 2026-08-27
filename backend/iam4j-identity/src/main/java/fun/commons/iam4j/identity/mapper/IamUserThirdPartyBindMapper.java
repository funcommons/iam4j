package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserThirdPartyBindDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamUserThirdPartyBindMapper extends BaseMapper<IamUserThirdPartyBindDO> {

    @Select("SELECT * FROM iami_user_third_party_bind WHERE user_id = #{userId} AND is_deleted = FALSE ORDER BY bound_at DESC")
    List<IamUserThirdPartyBindDO> listByUserId(Long userId);

    @Select("SELECT count(*) FROM iami_user_third_party_bind WHERE user_id = #{userId} AND platform_id = #{platformId} AND is_deleted = FALSE")
    long countByUserAndPlatform(Long userId, Long platformId);
}