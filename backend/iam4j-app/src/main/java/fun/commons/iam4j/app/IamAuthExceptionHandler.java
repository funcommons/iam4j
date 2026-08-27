package fun.commons.iam4j.app;

import fun.commons.framework4j.accesstoken.exception.AuthException;
import fun.commons.framework4j.web.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.http.HttpStatus;

/**
 * 处理 framework4j AuthException — framework4j v1.1.x 这个异常没继承 ApiException，
 * 默认 GlobalExceptionHandler 会按 Exception 兜底返回 HTTP 500。
 * 我们单独 handler 把它映射到 HTTP 401 + 业务码 10200-10299。
 */
@Slf4j
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IamAuthExceptionHandler {

    @ExceptionHandler(AuthException.class)
    public org.springframework.http.ResponseEntity<ApiResponse<?>> handleAuthException(AuthException e) {
        log.warn("[认证/授权异常] code={}, message={}", e.getCode(), e.getMessage());
        // 102xx 认证失败 → 401；103xx 权限不足（v1.4.1 角色校验 10300）→ 403
        HttpStatus status = e.getCode() >= 10300 && e.getCode() < 10400
                ? HttpStatus.FORBIDDEN : HttpStatus.UNAUTHORIZED;
        return org.springframework.http.ResponseEntity.status(status)
                .body(ApiResponse.fail(e.getCode(), e.getMessage()));
    }
}
