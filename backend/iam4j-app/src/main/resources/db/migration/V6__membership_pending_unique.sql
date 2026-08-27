-- ====================================================================
-- V6: membership 部分唯一索引扩展到 PENDING（P1 并发加固）
--
-- 原 uk_membership_active 只约束 status='ACTIVE'，两条并发邀请可同时
-- 插入重复 PENDING 行（check-then-act 竞态）。本迁移：
--   1. 先把存量重复 PENDING 归一（保留最早一条，其余置 REJECTED）
--   2. 重建部分唯一索引，覆盖 PENDING + ACTIVE
-- ====================================================================

-- 1. 存量重复 PENDING 归一
UPDATE iami_membership m
SET status = 'REJECTED'
WHERE m.status = 'PENDING'
  AND m.is_deleted = FALSE
  AND m.id NOT IN (
      SELECT MIN(id)
      FROM iami_membership
      WHERE status = 'PENDING' AND is_deleted = FALSE
      GROUP BY account_id, user_id, role_id
  );

-- 2. 重建唯一索引（覆盖 PENDING + ACTIVE）
DROP INDEX IF EXISTS uk_membership_active;
CREATE UNIQUE INDEX uk_membership_active
    ON iami_membership (account_id, user_id, role_id)
    WHERE status IN ('PENDING', 'ACTIVE') AND is_deleted = FALSE;
