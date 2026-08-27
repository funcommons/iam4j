package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamAccountMapper extends BaseMapper<IamAccountDO> {

    @Select("""
            SELECT a.*
              FROM iami_account a
              JOIN iami_membership m ON a.id = m.account_id
             WHERE m.user_id = #{userId} AND m.status = 'ACTIVE' AND a.is_deleted = FALSE AND m.is_deleted = FALSE
             ORDER BY a.type, a.id
            """)
    List<IamAccountDO> listActiveByUserId(Long userId);

    @Select("SELECT * FROM iami_account WHERE id = #{id} AND is_deleted = FALSE")
    IamAccountDO selectActiveById(Long id);

    /** ACCT-001 检查 type=PERSONAL 的同名账户（userId 通过 membership 间接查）— 简单按 type 列出 */
    default List<IamAccountDO> listByType(String type) {
        return selectList(new LambdaQueryWrapper<IamAccountDO>()
                .eq(IamAccountDO::getType, type)
                .eq(IamAccountDO::getIsDeleted, false)
                .orderByDesc(IamAccountDO::getId));
    }
}
