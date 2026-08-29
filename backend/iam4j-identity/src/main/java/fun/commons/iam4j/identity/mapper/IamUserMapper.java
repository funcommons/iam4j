package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamUserDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface IamUserMapper extends BaseMapper<IamUserDO> {

    /** P2-3 注销满 N 天的候选（按 updated_at 升序，匿名化会刷新 updated_at 天然幂等） */
    default List<IamUserDO> selectExpiredCancelled(OffsetDateTime cutoff, int limit) {
        return selectList(new LambdaQueryWrapper<IamUserDO>()
                .eq(IamUserDO::getStatus, "CANCELLED")
                .eq(IamUserDO::getIsDeleted, false)
                .lt(IamUserDO::getUpdatedAt, cutoff)
                .orderByAsc(IamUserDO::getUpdatedAt)
                .last("LIMIT " + limit));
    }
}
