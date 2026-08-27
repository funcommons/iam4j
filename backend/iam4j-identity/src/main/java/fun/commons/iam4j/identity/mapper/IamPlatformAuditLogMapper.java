package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamPlatformAuditLogDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface IamPlatformAuditLogMapper extends BaseMapper<IamPlatformAuditLogDO> {

    /**
     * PLAT-007 按平台分页查询审计日志（按 created_at DESC）。
     */
    default IPage<IamPlatformAuditLogDO> selectAuditByPlatformId(Page<IamPlatformAuditLogDO> page, @Param("platformId") Long platformId) {
        return selectPage(page, new LambdaQueryWrapper<IamPlatformAuditLogDO>()
                .eq(IamPlatformAuditLogDO::getPlatformId, platformId)
                .orderByDesc(IamPlatformAuditLogDO::getCreatedAt));
    }
}
