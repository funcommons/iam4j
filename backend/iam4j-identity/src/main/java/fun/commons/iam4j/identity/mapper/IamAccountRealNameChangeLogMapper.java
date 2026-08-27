package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamAccountRealNameChangeLogDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface IamAccountRealNameChangeLogMapper extends BaseMapper<IamAccountRealNameChangeLogDO> {

    @Select("SELECT * FROM iami_account_real_name_change_log WHERE id = #{id}")
    IamAccountRealNameChangeLogDO selectById(Long id);

    default IPage<IamAccountRealNameChangeLogDO> selectPageByAccountId(Page<IamAccountRealNameChangeLogDO> page,
                                                                       Long accountId,
                                                                       String changeType,
                                                                       String approvalStatus) {
        LambdaQueryWrapper<IamAccountRealNameChangeLogDO> q = new LambdaQueryWrapper<IamAccountRealNameChangeLogDO>()
                .eq(IamAccountRealNameChangeLogDO::getAccountId, accountId)
                .orderByDesc(IamAccountRealNameChangeLogDO::getCreatedAt);
        if (changeType != null && !changeType.isBlank()) q.eq(IamAccountRealNameChangeLogDO::getChangeType, changeType);
        if (approvalStatus != null && !approvalStatus.isBlank()) q.eq(IamAccountRealNameChangeLogDO::getApprovalStatus, approvalStatus);
        return selectPage(page, q);
    }

    /** 查是否有 PENDING 状态的 change（防重复申请） */
    default long countPendingByAccountId(Long accountId) {
        return selectCount(new LambdaQueryWrapper<IamAccountRealNameChangeLogDO>()
                .eq(IamAccountRealNameChangeLogDO::getAccountId, accountId)
                .eq(IamAccountRealNameChangeLogDO::getApprovalStatus, "PENDING"));
    }
}
