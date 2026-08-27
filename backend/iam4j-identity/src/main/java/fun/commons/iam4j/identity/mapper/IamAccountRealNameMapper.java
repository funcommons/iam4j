package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountRealNameDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface IamAccountRealNameMapper extends BaseMapper<IamAccountRealNameDO> {

    /** REAL-002 查当前实名 */
    @Select("SELECT * FROM iami_account_real_name WHERE account_id = #{accountId} AND is_current = TRUE")
    IamAccountRealNameDO selectCurrentByAccountId(Long accountId);

    /** REAL-006 列所有版本（按 version DESC） */
    default List<IamAccountRealNameDO> listVersionsByAccountId(Long accountId) {
        return selectList(new LambdaQueryWrapper<IamAccountRealNameDO>()
                .eq(IamAccountRealNameDO::getAccountId, accountId)
                .orderByDesc(IamAccountRealNameDO::getVersion));
    }

    /** 按 version 查询特定版本 */
    default IamAccountRealNameDO selectByAccountIdAndVersion(Long accountId, Integer version) {
        return selectOne(new LambdaQueryWrapper<IamAccountRealNameDO>()
                .eq(IamAccountRealNameDO::getAccountId, accountId)
                .eq(IamAccountRealNameDO::getVersion, version));
    }

    /** 按 credit_no_hash 查是否已存在当前实名 */
    @Select("SELECT 1 FROM iami_account_real_name WHERE credit_no_hash = #{creditNoHash} AND is_current = TRUE LIMIT 1")
    Integer countCurrentByCreditNoHash(String creditNoHash);

    /** 设历史版本 is_current=false — REAL-011 approve 时调用 */
    default int setAllNotCurrent(Long accountId) {
        return update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<IamAccountRealNameDO>()
                .eq(IamAccountRealNameDO::getAccountId, accountId)
                .eq(IamAccountRealNameDO::getIsCurrent, true)
                .set(IamAccountRealNameDO::getIsCurrent, false));
    }
}
