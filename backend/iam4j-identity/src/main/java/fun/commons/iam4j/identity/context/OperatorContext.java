package fun.commons.iam4j.identity.context;

import fun.commons.framework4j.accesstoken.context.TokenContext;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 操作者上下文 — 从 framework4j {@link TokenContext#getClaim} 读 uid，从当前 HTTP 请求读 IP。
 * <p>只允许 S2S 鉴权后的 controller 访问（{@code @RequiresToken} 拦截后会注入 token 上下文）；
 * 无 token 时返回 0L / "unknown"（保持下行兼容，不阻断尚未接入 token 的端点）。
 */
public final class OperatorContext {

    private OperatorContext() {}

    /** 从 token claims 取 uid；无 token 或缺失 uid → 0L */
    public static long currentUserId() {
        Object uid = TokenContext.getClaim("uid");
        if (uid == null) return 0L;
        if (uid instanceof Long l) return l;
        if (uid instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(uid.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    /** 当前 userId 的字符串形式（供 JSON 字段直接用） */
    public static String currentUserIdStr() {
        long uid = currentUserId();
        return uid == 0L ? "0" : String.valueOf(uid);
    }

    /**
     * 从 HTTP 请求头读客户端 IP；按 X-Forwarded-For → X-Real-IP → remoteAddr 顺序兜底。
     * <p>无请求上下文（embedded 模式 / 异步线程 / 定时任务）→ "embedded-no-http"，
     * 标识审计日志来源非 HTTP 通道，便于追溯（P1-6 修复，原 "unknown" 信息丢失）。
     */
    public static String currentIp() {
        HttpServletRequest req = currentRequest();
        if (req == null) return "embedded-no-http";
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            int comma = xff.indexOf(',');
            return (comma > 0 ? xff.substring(0, comma) : xff).trim();
        }
        String xri = req.getHeader("X-Real-IP");
        if (xri != null && !xri.isBlank()) return xri.trim();
        String ra = req.getRemoteAddr();
        return ra == null || ra.isBlank() ? "unknown" : ra;
    }

    private static HttpServletRequest currentRequest() {
        var attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            return sra.getRequest();
        }
        return null;
    }
}
