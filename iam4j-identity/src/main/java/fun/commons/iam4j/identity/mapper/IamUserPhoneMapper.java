package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserPhoneDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamUserPhoneMapper extends BaseMapper<IamUserPhoneDO> {

    @Select("SELECT * FROM iami_user_phone WHERE user_id = #{userId} AND is_deleted = FALSE ORDER BY is_primary DESC, created_at ASC")
    List<IamUserPhoneDO> listByUserId(Long userId);

    @Select("SELECT * FROM iami_user_phone WHERE id = #{id} AND is_deleted = FALSE")
    IamUserPhoneDO selectActiveById(Long id);

    /** 统计该 hash 的活跃记录数（用于 USER-001/004 查重）。 */
    default long countByPhoneHash(String phoneHash) {
        return selectCount(new LambdaQueryWrapper<IamUserPhoneDO>()
                .eq(IamUserPhoneDO::getPhoneHash, phoneHash)
                .eq(IamUserPhoneDO::getIsDeleted, false));
    }

    /** MEMB-018 batch-import 通过 phone_hash 找 user */
    default IamUserPhoneDO selectByPhoneHash(String phoneHash) {
        return selectOne(new LambdaQueryWrapper<IamUserPhoneDO>()
                .eq(IamUserPhoneDO::getPhoneHash, phoneHash)
                .eq(IamUserPhoneDO::getIsDeleted, false)
                .last("LIMIT 1"));
    }
}