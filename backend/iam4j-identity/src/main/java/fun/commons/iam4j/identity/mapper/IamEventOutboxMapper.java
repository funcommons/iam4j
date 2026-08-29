package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamEventOutboxDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.OffsetDateTime;
import java.util.List;

@Mapper
public interface IamEventOutboxMapper extends BaseMapper<IamEventOutboxDO> {

    /** 到期待投递（PENDING 且 next_attempt_at<=now），FIFO */
    default List<IamEventOutboxDO> selectDue(OffsetDateTime now, int limit) {
        return selectList(new LambdaQueryWrapper<IamEventOutboxDO>()
                .eq(IamEventOutboxDO::getStatus, IamEventOutboxDO.STATUS_PENDING)
                .le(IamEventOutboxDO::getNextAttemptAt, now)
                .orderByAsc(IamEventOutboxDO::getNextAttemptAt)
                .last("LIMIT " + limit));
    }

    /** 记账式更新：由 service 显式构造状态变更行（避免 updateById 全字段覆盖歧义） */
    default int transition(Long id, IamEventOutboxDO patch) {
        patch.setId(id);
        return updateById(patch);
    }
}
