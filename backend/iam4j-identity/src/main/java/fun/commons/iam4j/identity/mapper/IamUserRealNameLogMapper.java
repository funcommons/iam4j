package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamUserRealNameLogDO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface IamUserRealNameLogMapper extends BaseMapper<IamUserRealNameLogDO> {

    default IPage<IamUserRealNameLogDO> selectPageByUserId(Page<IamUserRealNameLogDO> page, Long userId) {
        return selectPage(page, new LambdaQueryWrapper<IamUserRealNameLogDO>()
                .eq(IamUserRealNameLogDO::getUserId, userId)
                .orderByDesc(IamUserRealNameLogDO::getVerifiedAt));
    }
}
