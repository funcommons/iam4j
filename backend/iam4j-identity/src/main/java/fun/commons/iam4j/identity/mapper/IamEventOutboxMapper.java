package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamEventOutboxDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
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

    /**
     * CAS 认领（借鉴 benefit4j OutboxPublisher 的条件更新防并发）：
     * status 仍 PENDING 且 retry_count 未变才认领成功，认领即把 next_attempt_at
     * 推迟 claim 窗口 — 多实例并发 dispatch 时只有一个赢者，其余跳过。
     *
     * @return 1=认领成功（本实例负责投递）；0=已被认领/状态已变，跳过
     */
    default int claimForDispatch(Long id, Integer expectedRetry, OffsetDateTime now, long claimWindowMs) {
        return update(null, new LambdaUpdateWrapper<IamEventOutboxDO>()
                .eq(IamEventOutboxDO::getId, id)
                .eq(IamEventOutboxDO::getStatus, IamEventOutboxDO.STATUS_PENDING)
                .eq(IamEventOutboxDO::getRetryCount, expectedRetry)
                .set(IamEventOutboxDO::getNextAttemptAt, now.plus(claimWindowMs, ChronoUnit.MILLIS)));
    }
}
