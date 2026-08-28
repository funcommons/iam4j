package fun.commons.iam4j.identity.dto;

/**
 * 手机号 → 用户 解析结果（USER-020 邀请/绑定场景的最小视图）。
 *
 * <p>刻意不回传手机号本身（调用方本来就有）；仅暴露定位所需的 id/昵称/状态。
 */
public record UserResolveDto(
        /** 字符串化雪花 ID — 避免超出 JS Number 精度被截断 */
        String userId,
        String nickname,
        String status
) {}
