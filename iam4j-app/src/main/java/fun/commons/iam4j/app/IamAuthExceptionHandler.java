package fun.commons.iam4j.app;

import fun.commons.framework4j.accesstoken.exception.AuthException;
import fun.commons.framework4j.web.ApiResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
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
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public ApiResponse<?> handleAuthException(AuthException e) {
        log.warn("[认证异常] code={}, message={}", e.getCode(), e.getMessage());
        return ApiResponse.fail(e.getCode(), e.getMessage());
    }
}
