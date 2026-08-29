package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamWebhookSubscriberDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamWebhookSubscriberMapper extends BaseMapper<IamWebhookSubscriberDO> {

    default List<IamWebhookSubscriberDO> selectActive() {
        return selectList(new LambdaQueryWrapper<IamWebhookSubscriberDO>()
                .eq(IamWebhookSubscriberDO::getIsActive, true));
    }
}
