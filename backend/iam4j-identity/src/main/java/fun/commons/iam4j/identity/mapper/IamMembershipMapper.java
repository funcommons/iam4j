package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamMembershipDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamMembershipMapper extends BaseMapper<IamMembershipDO> {

    @Select("SELECT * FROM iami_membership WHERE id = #{id} AND is_deleted = FALSE")
    IamMembershipDO selectActiveById(Long id);

    default IamMembershipDO selectActiveByAccountAndUser(Long accountId, Long userId) {
        return selectOne(new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getAccountId, accountId)
                .eq(IamMembershipDO::getUserId, userId)
                .eq(IamMembershipDO::getIsDeleted, false)
                .last("LIMIT 1"));
    }

    /** MEMB-006 列 PENDING 邀请 */
    default List<IamMembershipDO> listPendingByAccountId(Long accountId) {
        return selectList(new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getAccountId, accountId)
                .eq(IamMembershipDO::getStatus, "PENDING")
                .eq(IamMembershipDO::getIsDeleted, false)
                .orderByDesc(IamMembershipDO::getCreatedAt));
    }

    /** MEMB-009 分页查成员（可按 status / roleId 过滤） */
    default IPage<IamMembershipDO> pageMembers(Page<IamMembershipDO> page, Long accountId, String status, Long roleId) {
        LambdaQueryWrapper<IamMembershipDO> q = new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getAccountId, accountId)
                .eq(IamMembershipDO::getIsDeleted, false)
                .orderByAsc(IamMembershipDO::getId);
        if (status != null && !status.isBlank()) q.eq(IamMembershipDO::getStatus, status);
        if (roleId != null) q.eq(IamMembershipDO::getRoleId, roleId);
        return selectPage(page, q);
    }

    /**
     * MEMB-021 批量导出（可按 status / roleId / updatedAt 过滤）。
     * <p>{@code updatedSince} 非空时只返回该时刻之后有变更的行 — 增量对账游标，
     * 调用方以上次拉取时间续传即可近似近实时同步。按 id 升序保证翻页稳定。
     */
    default IPage<IamMembershipDO> listForExport(Page<IamMembershipDO> page, Long accountId,
                                                 String status, Long roleId,
                                                 java.time.OffsetDateTime updatedSince) {
        LambdaQueryWrapper<IamMembershipDO> q = new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getAccountId, accountId)
                .eq(IamMembershipDO::getIsDeleted, false)
                .orderByAsc(IamMembershipDO::getId);
        if (status != null && !status.isBlank()) q.eq(IamMembershipDO::getStatus, status);
        if (roleId != null) q.eq(IamMembershipDO::getRoleId, roleId);
        if (updatedSince != null) q.gt(IamMembershipDO::getUpdatedAt, updatedSince);
        return selectPage(page, q);
    }

    /** MEMB-005 查 active 重复 — 走 uk_membership_active 部分唯一索引 */
    default long countActiveByAccountUserRole(Long accountId, Long userId, Long roleId) {
        return selectCount(new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getAccountId, accountId)
                .eq(IamMembershipDO::getUserId, userId)
                .eq(IamMembershipDO::getRoleId, roleId)
                .eq(IamMembershipDO::getStatus, "ACTIVE")
                .eq(IamMembershipDO::getIsDeleted, false));
    }

    /** MEMB-007/008 接受/拒绝邀请 */
    default IamMembershipDO selectPendingById(Long id) {
        return selectOne(new LambdaQueryWrapper<IamMembershipDO>()
                .eq(IamMembershipDO::getId, id)
                .eq(IamMembershipDO::getStatus, "PENDING")
                .eq(IamMembershipDO::getIsDeleted, false));
    }
}
