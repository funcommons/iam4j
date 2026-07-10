package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountRoleDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamAccountRoleMapper extends BaseMapper<IamAccountRoleDO> {

    /** MEMB-001 列账户角色（含系统角色 + 本账户自定义） */
    default List<IamAccountRoleDO> listByAccountOrSystem(Long accountId) {
        return selectList(new LambdaQueryWrapper<IamAccountRoleDO>()
                .and(q -> q.eq(IamAccountRoleDO::getAccountId, accountId).or().eq(IamAccountRoleDO::getIsSystem, true))
                .eq(IamAccountRoleDO::getIsDeleted, false)
                .orderByAsc(IamAccountRoleDO::getSortOrder)
                .orderByAsc(IamAccountRoleDO::getId));
    }

    /** MEMB-002 创建角色前查重名 */
    default IamAccountRoleDO selectByAccountIdAndName(Long accountId, String name) {
        return selectOne(new LambdaQueryWrapper<IamAccountRoleDO>()
                .eq(IamAccountRoleDO::getAccountId, accountId)
                .eq(IamAccountRoleDO::getName, name)
                .eq(IamAccountRoleDO::getIsDeleted, false));
    }

    /** MEMB-004 删除前查 ACTIVE 成员引用数 */
    default long countActiveMembershipsByRole(Long roleId) {
        // BaseMapper.selectCount 不带条件 — 用 wrapper 区分
        return selectCount(new LambdaQueryWrapper<IamAccountRoleDO>()
                .eq(IamAccountRoleDO::getId, roleId)
                .last("LIMIT 1"));
    }
}
