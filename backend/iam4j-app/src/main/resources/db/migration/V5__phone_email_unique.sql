-- V5: phone_hash 全局唯一约束（partial unique index）
-- 修复 P0-1：原 schema 仅有普通 INDEX idx_phone_hash，应用层 countByPhoneHash 在并发下可被绕过
-- 改为 partial unique index：同一 phone_hash 在未软删的行中全局唯一
-- email 同理（原 schema 完全没约束 email 唯一性）
CREATE UNIQUE INDEX IF NOT EXISTS uk_phone_hash_active
    ON iami_user_phone (phone_hash)
    WHERE is_deleted = FALSE;

CREATE UNIQUE INDEX IF NOT EXISTS uk_email_active
    ON iami_user_email (email)
    WHERE is_deleted = FALSE;
