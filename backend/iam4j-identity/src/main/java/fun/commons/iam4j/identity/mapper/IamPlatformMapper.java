package fun.commons.iam4j.identity.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import fun.commons.iam4j.identity.entity.IamPlatformDO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.util.StringUtils;

@Mapper
public interface IamPlatformMapper extends BaseMapper<IamPlatformDO> {

    @Select("SELECT * FROM iami_platform WHERE platform_type = #{platformType} AND is_active = TRUE AND is_deleted = FALSE LIMIT 1")
    IamPlatformDO selectActiveByType(String platformType);

    /** PLAT-002 / PLAT-004 查重：忽略 is_active，看软删即可 */
    @Select("SELECT * FROM iami_platform WHERE platform_type = #{platformType} AND is_deleted = FALSE LIMIT 1")
    IamPlatformDO selectByType(String platformType);

    /** PLAT-005 / PLAT-006 取行 — 不限 is_active（管理员改下架行也允许） */
    @Select("SELECT * FROM iami_platform WHERE id = #{id} AND is_deleted = FALSE LIMIT 1")
    IamPlatformDO selectActiveById(@Param("id") Long id);

    /**
     * PLAT-003 管理列表分页查询（status: ACTIVE / INACTIVE / ALL）。
     * <p>用 {@link LambdaQueryWrapper} 动态组装，避免写 XML。
     */
    default IPage<IamPlatformDO> selectAdminPage(Page<IamPlatformDO> page, String keyword, String status) {
        LambdaQueryWrapper<IamPlatformDO> q = new LambdaQueryWrapper<>();
        q.eq(IamPlatformDO::getIsDeleted, false);
        if (StringUtils.hasText(keyword)) {
            q.and(w -> w.like(IamPlatformDO::getPlatformType, keyword)
                       .or().like(IamPlatformDO::getPlatformName, keyword));
        }
        if ("ACTIVE".equalsIgnoreCase(status)) {
            q.eq(IamPlatformDO::getIsActive, true);
        } else if ("INACTIVE".equalsIgnoreCase(status)) {
            q.eq(IamPlatformDO::getIsActive, false);
        }
        // ALL → 不加 is_active 过滤
        q.orderByAsc(IamPlatformDO::getSortOrder).orderByAsc(IamPlatformDO::getId);
        return selectPage(page, q);
    }
}
