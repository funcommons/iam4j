-- V11 — 平台凭证运行时闭环（R2）：secret 改双存
-- secret_hash（单向，兼容既有语义）+ secret_encrypted（AES-GCM 可逆，供 HMAC 验签还原密钥）
ALTER TABLE iami_platform_credential ADD COLUMN IF NOT EXISTS secret_encrypted BYTEA;

COMMENT ON COLUMN iami_platform_credential.secret_encrypted IS 'AES-GCM(kms) 可逆密文 — 平台带签名调 /v1/platform/** 时由 SecretProvider 还原验签';
