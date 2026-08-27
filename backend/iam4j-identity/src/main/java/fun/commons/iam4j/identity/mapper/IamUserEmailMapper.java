package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserEmailDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamUserEmailMapper extends BaseMapper<IamUserEmailDO> {

    @Select("SELECT * FROM iami_user_email WHERE user_id = #{userId} AND is_deleted = FALSE ORDER BY is_primary DESC, created_at ASC")
    List<IamUserEmailDO> listByUserId(Long userId);

    @Select("SELECT * FROM iami_user_email WHERE id = #{id} AND is_deleted = FALSE")
    IamUserEmailDO selectActiveById(Long id);
}