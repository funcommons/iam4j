package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamAccountRealNameLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IamAccountRealNameLogMapper extends BaseMapper<IamAccountRealNameLogDO> {

    default IPage<IamAccountRealNameLogDO> selectPageByAccountId(Page<IamAccountRealNameLogDO> page,
                                                                Long accountId,
                                                                Integer version) {
        LambdaQueryWrapper<IamAccountRealNameLogDO> q = new LambdaQueryWrapper<IamAccountRealNameLogDO>()
                .eq(IamAccountRealNameLogDO::getAccountId, accountId)
                .orderByDesc(IamAccountRealNameLogDO::getVersion)
                .orderByDesc(IamAccountRealNameLogDO::getVerifiedAt);
        if (version != null) {
            q.eq(IamAccountRealNameLogDO::getVersion, version);
        }
        return selectPage(page, q);
    }
}
