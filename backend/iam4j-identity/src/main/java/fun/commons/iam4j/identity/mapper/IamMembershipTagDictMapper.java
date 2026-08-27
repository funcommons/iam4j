package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamMembershipTagDictDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamMembershipTagDictMapper extends BaseMapper<IamMembershipTagDictDO> {

    default IamMembershipTagDictDO selectByCategoryValue(String category, String tagValue) {
        return selectOne(new LambdaQueryWrapper<IamMembershipTagDictDO>()
                .eq(IamMembershipTagDictDO::getCategory, category)
                .eq(IamMembershipTagDictDO::getTagValue, tagValue));
    }

    default List<IamMembershipTagDictDO> listByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return selectBatchIds(ids);
    }
}
