package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountTagDictDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamAccountTagDictMapper extends BaseMapper<IamAccountTagDictDO> {

    @Select("SELECT * FROM iami_account_tag_dict WHERE category = #{category} AND tag_value = #{tagValue}")
    IamAccountTagDictDO selectByCategoryValue(@Param("category") String category, @Param("tagValue") String tagValue);

    default List<IamAccountTagDictDO> listByIds(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return selectBatchIds(ids);
    }

    default List<IamAccountTagDictDO> listByCategory(String category) {
        return selectList(new LambdaQueryWrapper<IamAccountTagDictDO>()
                .eq(IamAccountTagDictDO::getCategory, category)
                .orderByAsc(IamAccountTagDictDO::getSortOrder)
                .orderByAsc(IamAccountTagDictDO::getId));
    }
}
