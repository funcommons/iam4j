-- V10 — Webhook 订阅者补 access_key（R1 签名对齐 mc-java-security §6）
-- 出站签名串 = METHOD\nPATH\nTIMESTAMP\nNONCE\nBODY_MD5（SignatureUtil.buildStringToSign），
-- 订阅方校验需以 X-Access-Key 定位密钥（fwk4j SignatureInterceptor + SecretProvider 惯例）。
ALTER TABLE iami_webhook_subscriber ADD COLUMN IF NOT EXISTS access_key VARCHAR(64);
CREATE UNIQUE INDEX IF NOT EXISTS uk_webhook_access_key
    ON iami_webhook_subscriber (access_key);

COMMENT ON COLUMN iami_webhook_subscriber.access_key IS '订阅方校验签名时的 X-Access-Key 标识';
