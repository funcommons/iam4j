package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountTagDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamAccountTagMapper extends BaseMapper<IamAccountTagDO> {

    default List<IamAccountTagDO> listByAccountId(Long accountId) {
        return selectList(new LambdaQueryWrapper<IamAccountTagDO>()
                .eq(IamAccountTagDO::getAccountId, accountId));
    }

    /** ACCT-012 全量替换：DELETE 旧 + 业务层 INSERT 新（同事务） */
    default int deleteAllByAccountId(Long accountId) {
        return delete(new LambdaQueryWrapper<IamAccountTagDO>()
                .eq(IamAccountTagDO::getAccountId, accountId));
    }
}
