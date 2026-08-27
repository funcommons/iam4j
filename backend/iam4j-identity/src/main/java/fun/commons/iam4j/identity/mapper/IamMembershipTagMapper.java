package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamMembershipTagDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamMembershipTagMapper extends BaseMapper<IamMembershipTagDO> {

    default List<IamMembershipTagDO> listByMembershipId(Long membershipId) {
        return selectList(new LambdaQueryWrapper<IamMembershipTagDO>()
                .eq(IamMembershipTagDO::getMembershipId, membershipId));
    }

    default int deleteAllByMembershipId(Long membershipId) {
        return delete(new LambdaQueryWrapper<IamMembershipTagDO>()
                .eq(IamMembershipTagDO::getMembershipId, membershipId));
    }
}
