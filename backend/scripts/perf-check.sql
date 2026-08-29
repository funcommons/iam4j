-- 性能基线检查（C）— 配合 perf-seed.sql 的量级执行；SQL 与 IamAuditQueryMapper 保持一致
\timing on
-- 1 无过滤 首页
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t ORDER BY created_at DESC LIMIT 20 OFFSET 0;
-- 2 无过滤 count
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT COUNT(*) FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t;
-- 3 source 过滤
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t WHERE source='MEMBERSHIP' ORDER BY created_at DESC LIMIT 20;
-- 4 action ILIKE
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t WHERE action ILIKE '%ROLE%' ORDER BY created_at DESC LIMIT 20;
-- 5 时间段
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t WHERE created_at >= now() - interval '30 days' ORDER BY created_at DESC LIMIT 20;
-- 6 深分页 OFFSET 50000
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM (SELECT * FROM (
    SELECT 'ACCOUNT'::varchar AS source, change_type AS action, account_id::varchar AS target_id,
           operator_id::varchar AS actor_id, reason AS summary, NULL::varchar AS trace_id, created_at
    FROM iami_account_change_log
    UNION ALL
    SELECT 'REALNAME'::varchar, change_type, account_id::varchar, operator_id::varchar,
           approval_status, NULL::varchar, created_at FROM iami_account_real_name_change_log
    UNION ALL
    SELECT 'MEMBERSHIP'::varchar, action, membership_id::varchar, operator_id::varchar,
           reason, NULL::varchar, created_at FROM iami_membership_audit_log
    UNION ALL
    SELECT 'PLATFORM'::varchar, action, platform_id::varchar, operator_id::varchar,
           '', NULL::varchar, created_at FROM iami_platform_audit_log
    UNION ALL
    SELECT 'CONSOLE'::varchar, action, COALESCE(target_id, ''), COALESCE(actor, ''),
           CONCAT(COALESCE(result, ''), CASE WHEN error_message IS NOT NULL AND error_message != ''
                  THEN ': ' || error_message ELSE '' END), trace_id, "timestamp" AS created_at
    FROM audit_log
) t) t ORDER BY created_at DESC LIMIT 20 OFFSET 50000;
-- 7 resolve-user：按 phone_hash
EXPLAIN (ANALYZE, TIMING OFF, SUMMARY ON) SELECT * FROM iami_user_phone WHERE phone_hash = md5('perf50000');
