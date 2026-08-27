package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamAccountChangeLogDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IamAccountChangeLogMapper extends BaseMapper<IamAccountChangeLogDO> {

    default IPage<IamAccountChangeLogDO> selectPageByAccountId(Page<IamAccountChangeLogDO> page,
                                                                Long accountId,
                                                                String changeType) {
        LambdaQueryWrapper<IamAccountChangeLogDO> q = new LambdaQueryWrapper<IamAccountChangeLogDO>()
                .eq(IamAccountChangeLogDO::getAccountId, accountId)
                .orderByDesc(IamAccountChangeLogDO::getCreatedAt);
        if (changeType != null && !changeType.isBlank()) {
            q.eq(IamAccountChangeLogDO::getChangeType, changeType);
        }
        return selectPage(page, q);
    }
}
