package fun.commons.iam4j.identity.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 控制台统计聚合查询 — 只读、跨域、非敏感计数。
 * <p>统一约定：行别名 {@code day}/{@code type}/{@code account_id}/{@code name}/{@code total}，
 * 组装为 {@link fun.commons.iam4j.identity.dto.ConsoleStatsDto} 在 service 层完成。
 */
@Mapper
public interface IamStatsMapper {

    @Select("SELECT COUNT(*) FROM iami_user WHERE is_deleted = FALSE")
    long countUsers();

    @Select("SELECT COUNT(*) FROM iami_account WHERE is_deleted = FALSE")
    long countAccounts();

    @Select("SELECT COUNT(*) FROM iami_membership WHERE is_deleted = FALSE")
    long countMemberships();

    @Select("SELECT COUNT(*) FROM iami_account_real_name_change_log WHERE approval_status = 'PENDING'")
    long countPendingRealNameChanges();

    @Select("SELECT COUNT(*) FROM iami_membership WHERE status = 'PENDING' AND is_deleted = FALSE")
    long countPendingInvitations();

    @Select("""
            SELECT TO_CHAR(created_at, 'YYYY-MM-DD') AS day, COUNT(*) AS total
            FROM iami_user
            WHERE is_deleted = FALSE AND created_at >= CURRENT_DATE - INTERVAL '30 days'
            GROUP BY 1 ORDER BY 1""")
    List<Map<String, Object>> usersCreatedDaily();

    @Select("""
            SELECT type, COUNT(*) AS total
            FROM iami_account
            WHERE is_deleted = FALSE
            GROUP BY type ORDER BY 2 DESC""")
    List<Map<String, Object>> accountTypeDistribution();

    @Select("""
            SELECT m.account_id AS account_id, a.name AS name, COUNT(*) AS total
            FROM iami_membership m
            JOIN iami_account a ON a.id = m.account_id
            WHERE m.is_deleted = FALSE AND m.status = 'ACTIVE' AND a.is_deleted = FALSE
            GROUP BY m.account_id, a.name
            ORDER BY 3 DESC LIMIT 5""")
    List<Map<String, Object>> topAccountsByMembers();
}
