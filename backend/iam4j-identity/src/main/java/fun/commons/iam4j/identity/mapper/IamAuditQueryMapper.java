package fun.commons.iam4j.identity.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 统一审计查询 — 五源 UNION ALL 只读聚合。
 *
 * <p>来源与列映射：
 * <ul>
 *   <li>ACCOUNT     ← iami_account_change_log（change_type / reason）</li>
 *   <li>REALNAME    ← iami_account_real_name_change_log（change_type / approval_status 作为 summary）</li>
 *   <li>MEMBERSHIP  ← iami_membership_audit_log（action / reason）</li>
 *   <li>PLATFORM    ← iami_platform_audit_log（action，快照不入列表）</li>
 *   <li>CONSOLE     ← framework4j audit_log（@Auditable，hash 链；result+error_message 归并为 summary）</li>
 * </ul>
 * 行别名统一 source/action/target_id/actor_id/summary/trace_id/created_at，
 * 组装 DTO 在 service 层完成。排序固定 created_at DESC。
 */
@Mapper
public interface IamAuditQueryMapper {

    String UNION = """
            SELECT * FROM (
                SELECT 'ACCOUNT'::varchar   AS source, change_type AS action,
                       account_id::varchar  AS target_id, operator_id::varchar AS actor_id,
                       reason               AS summary, NULL::varchar AS trace_id, created_at
                FROM iami_account_change_log
                UNION ALL
                SELECT 'REALNAME'::varchar, change_type,
                       account_id::varchar, operator_id::varchar,
                       approval_status, NULL::varchar, created_at
                FROM iami_account_real_name_change_log
                UNION ALL
                SELECT 'MEMBERSHIP'::varchar, action,
                       membership_id::varchar, operator_id::varchar,
                       reason, NULL::varchar, created_at
                FROM iami_membership_audit_log
                UNION ALL
                SELECT 'PLATFORM'::varchar, action,
                       platform_id::varchar, operator_id::varchar,
                       '' , NULL::varchar, created_at
                FROM iami_platform_audit_log
                UNION ALL
                SELECT 'CONSOLE'::varchar, action,
                       COALESCE(target_id, ''), COALESCE(actor, ''),
                       CONCAT(COALESCE(result, ''),
                              CASE WHEN error_message IS NOT NULL AND error_message != ''
                                   THEN ': ' || error_message ELSE '' END),
                       trace_id, "timestamp"
                FROM audit_log
            ) t
            """;

    @Select("<script>" + UNION
            + "<where>"
            + "  <if test='source != null and source != \"\"'> AND source = #{source}</if>"
            + "  <if test='action != null and action != \"\"'> AND action ILIKE CONCAT('%', #{action}, '%')</if>"
            + "  <if test='actor != null'> AND actor_id = #{actor}::varchar</if>"
            + "  <if test='from != null'> AND created_at &gt;= #{from}</if>"
            + "  <if test='to != null'> AND created_at &lt;= #{to}</if>"
            + "</where>"
            + "ORDER BY created_at DESC LIMIT #{size} OFFSET #{offset}"
            + "</script>")
    List<Map<String, Object>> search(@Param("source") String source,
                                     @Param("action") String action,
                                     @Param("actor") Long actor,
                                     @Param("from") OffsetDateTime from,
                                     @Param("to") OffsetDateTime to,
                                     @Param("size") int size,
                                     @Param("offset") int offset);

    @Select("<script>SELECT COUNT(*) FROM (" + UNION
            + "<where>"
            + "  <if test='source != null and source != \"\"'> AND source = #{source}</if>"
            + "  <if test='action != null and action != \"\"'> AND action ILIKE CONCAT('%', #{action}, '%')</if>"
            + "  <if test='actor != null'> AND actor_id = #{actor}::varchar</if>"
            + "  <if test='from != null'> AND created_at &gt;= #{from}</if>"
            + "  <if test='to != null'> AND created_at &lt;= #{to}</if>"
            + "</where>"
            + ") c</script>")
    long count(@Param("source") String source,
               @Param("action") String action,
               @Param("actor") Long actor,
               @Param("from") OffsetDateTime from,
               @Param("to") OffsetDateTime to);
}
