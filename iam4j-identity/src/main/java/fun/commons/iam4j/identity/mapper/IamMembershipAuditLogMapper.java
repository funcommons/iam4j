package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamMembershipAuditLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IamMembershipAuditLogMapper extends BaseMapper<IamMembershipAuditLogDO> {

    default IPage<IamMembershipAuditLogDO> selectPageByUserId(Page<IamMembershipAuditLogDO> page, Long userId) {
        return selectPage(page, new LambdaQueryWrapper<IamMembershipAuditLogDO>()
                .eq(IamMembershipAuditLogDO::getUserId, userId)
                .orderByDesc(IamMembershipAuditLogDO::getCreatedAt));
    }

    default IPage<IamMembershipAuditLogDO> selectPageByAccountAndUser(Page<IamMembershipAuditLogDO> page,
                                                                    Long accountId, Long userId) {
        return selectPage(page, new LambdaQueryWrapper<IamMembershipAuditLogDO>()
                .eq(IamMembershipAuditLogDO::getAccountId, accountId)
                .eq(IamMembershipAuditLogDO::getUserId, userId)
                .orderByDesc(IamMembershipAuditLogDO::getCreatedAt));
    }
}
