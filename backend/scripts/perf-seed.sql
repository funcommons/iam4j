-- =====================================================================
-- 性能基线种子数据（C）— 仅用于本地/测试库灌量，严禁生产执行
-- 用法: docker exec -i compose-pg-1 psql -U admin -d iam4j < perf-seed.sql
-- 幂等: 以 id 起点 9_000_000_000_000 区段判定，重复执行先清理再灌
-- 规模: user 10w / phone 10w / account 1w / membership 5w /
--       membership_audit 10w / account_change 10w / platform_audit 5w /
--       realname_change 5w / framework audit_log 5w
-- =====================================================================

CREATE TABLE IF NOT EXISTS perf_seed_guard (id INT PRIMARY KEY);

DO $$
BEGIN
  IF (SELECT count(*) FROM perf_seed_guard) = 0 THEN
    INSERT INTO perf_seed_guard VALUES (1);

    -- 用户域
    INSERT INTO iami_user (id, nickname, status, created_at)
    SELECT 9000000000000 + g, 'perf_user_' || g, 'ACTIVE',
           now() - (g % 365) * interval '1 day'
    FROM generate_series(1, 100000) g;

    INSERT INTO iami_user_phone (id, user_id, phone_hash, phone_encrypted, is_primary, created_at)
    SELECT 9000000000000 + g, 9000000000000 + g,
           md5('perf' || g), decode(md5('enc' || g), 'hex'), TRUE, now()
    FROM generate_series(1, 100000) g;

    -- 账户域
    INSERT INTO iami_account (id, name, type, status, created_at)
    SELECT 9000000000000 + g, 'perf_acct_' || g,
           CASE WHEN g % 3 = 0 THEN 'ENTERPRISE' ELSE 'PERSONAL' END,
           'ACTIVE', now() - (g % 200) * interval '1 day'
    FROM generate_series(1, 10000) g;

    INSERT INTO iami_account_role (id, account_id, name, display_name, is_system, sort_order, created_at)
    SELECT 9000000000000 + g, 9000000000000 + g, 'dev', '开发', FALSE, 1, now()
    FROM generate_series(1, 10000) g;

    -- 成员关系域（每账户 5 成员）
    INSERT INTO iami_membership (id, account_id, user_id, role_id, status, joined_at, created_at, updated_at)
    SELECT 9000000000000 + g,
           9000000000000 + ((g - 1) / 5 + 1),
           9000000000000 + ((g * 7) % 100000) + 1,
           9000000000000 + ((g - 1) / 5 + 1),
           CASE WHEN g % 20 = 0 THEN 'PENDING' ELSE 'ACTIVE' END,
           now() - (g % 100) * interval '1 day',
           now() - (g % 100) * interval '1 day',
           now() - (g % 30) * interval '1 day'
    FROM generate_series(1, 50000) g;

    -- 审计四源 + 框架 audit_log
    INSERT INTO iami_membership_audit_log (id, membership_id, account_id, user_id, action, before_value, after_value, operator_id, reason, created_at)
    SELECT 9000000000000 + g, 9000000000000 + ((g % 50000) + 1),
           9000000000000 + ((g % 10000) + 1), 9000000000000 + ((g * 3) % 100000) + 1,
           CASE g % 4 WHEN 0 THEN 'INVITE' WHEN 1 THEN 'ACCEPT' WHEN 2 THEN 'ROLE_CHANGE' ELSE 'REMOVE' END,
           '{}'::jsonb, '{}'::jsonb, 1, 'perf', now() - (g % 90) * interval '1 day'
    FROM generate_series(1, 100000) g;

    INSERT INTO iami_account_change_log (id, account_id, change_type, before_value, after_value, operator_id, reason, created_at)
    SELECT 9000000000000 + g, 9000000000000 + ((g % 10000) + 1),
           CASE g % 2 WHEN 0 THEN 'STATUS_CHANGE' ELSE 'NAME_CHANGE' END,
           '{}'::jsonb, '{}'::jsonb, 1, 'perf', now() - (g % 120) * interval '1 day'
    FROM generate_series(1, 100000) g;

    INSERT INTO iami_account_real_name_change_log (id, account_id, change_type, before_value, after_value, operator_id, approver_id, approval_status, reason, created_at)
    SELECT 9000000000000 + g, 9000000000000 + ((g % 10000) + 1),
           'LEGAL_PERSON', '{}'::jsonb, '{}'::jsonb, 1, 1,
           CASE WHEN g % 5 = 0 THEN 'PENDING' ELSE 'APPROVED' END, 'perf',
           now() - (g % 80) * interval '1 day'
    FROM generate_series(1, 50000) g;

    INSERT INTO iami_platform_audit_log (id, platform_id, action, before_value, after_value, operator_id, created_at)
    SELECT 9000000000000 + g, ((g % 20) + 1),
           CASE g % 2 WHEN 0 THEN 'UPDATE' ELSE 'ACTIVATE' END,
           '{}'::jsonb, '{}'::jsonb, 1, now() - (g % 60) * interval '1 day'
    FROM generate_series(1, 50000) g;

    INSERT INTO audit_log (action, target_type, target_id, actor, result, "timestamp", prev_hash, hash)
    SELECT 'MEMBER_INVITE', 'membership', (9000000000000 + ((g % 50000) + 1))::text,
           (g % 3)::text, 'SUCCESS', now() - (g % 90) * interval '1 day', '0', md5('h' || g)
    FROM generate_series(1, 50000) g;
  END IF;
END $$;

ANALYZE iami_user; ANALYZE iami_user_phone; ANALYZE iami_account;
ANALYZE iami_membership; ANALYZE iami_membership_audit_log;
ANALYZE iami_account_change_log; ANALYZE iami_account_real_name_change_log;
ANALYZE iami_platform_audit_log; ANALYZE audit_log;
