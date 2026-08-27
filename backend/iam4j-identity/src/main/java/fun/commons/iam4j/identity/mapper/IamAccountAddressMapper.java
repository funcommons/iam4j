package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import fun.commons.iam4j.identity.entity.IamAccountAddressDO;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface IamAccountAddressMapper extends BaseMapper<IamAccountAddressDO> {

    default List<IamAccountAddressDO> listActiveByAccountId(Long accountId) {
        return selectList(new LambdaQueryWrapper<IamAccountAddressDO>()
                .eq(IamAccountAddressDO::getAccountId, accountId)
                .eq(IamAccountAddressDO::getIsDeleted, false)
                .orderByDesc(IamAccountAddressDO::getIsDefault)
                .orderByDesc(IamAccountAddressDO::getId));
    }

    /** ACCT-008/009 设默认地址：先清旧 default（依赖 partial unique uk_address_default 兜底） */
    default int clearDefaultForAccount(Long accountId) {
        return update(new LambdaUpdateWrapper<IamAccountAddressDO>()
                .eq(IamAccountAddressDO::getAccountId, accountId)
                .eq(IamAccountAddressDO::getIsDefault, true)
                .eq(IamAccountAddressDO::getIsDeleted, false)
                .set(IamAccountAddressDO::getIsDefault, false));
    }
}
