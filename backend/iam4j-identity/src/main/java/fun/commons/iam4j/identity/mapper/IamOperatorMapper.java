package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamOperatorDO;
import org.apache.ibatis.annotations.Mapper;

import java.time.OffsetDateTime;

@Mapper
public interface IamOperatorMapper extends BaseMapper<IamOperatorDO> {

    /** 按明文 key 的 SHA-256 查找（不限状态 — 调用方需区分"不存在"与"已停用"） */
    default IamOperatorDO selectByKeyHash(String keyHash) {
        return selectOne(new LambdaQueryWrapper<IamOperatorDO>()
                .eq(IamOperatorDO::getKeyHash, keyHash)
                .last("LIMIT 1"));
    }

    default int markLogin(Long id, OffsetDateTime loginAt) {
        IamOperatorDO patch = new IamOperatorDO();
        patch.setId(id);
        patch.setLastLoginAt(loginAt);
        return updateById(patch);
    }
}
