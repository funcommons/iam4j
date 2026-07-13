package fun.commons.iam4j.identity.exception;

import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.dto.ErrorCode;

/**
 * IAM 业务异常 — 继承 framework4j 的 ApiException，由 GlobalExceptionHandler 统一映射为 ApiResponse.fail。
 *
 * <p><b>错误码映射策略</b>（P0-3 修复）：
 * <ul>
 *   <li>通用码段 10100-10404 → 直接用 framework4j ApiCode（NOT_FOUND / UNIQUE_CONFLICT 等）</li>
 *   <li>业务码段 10601-10614 → 保留原 code，前端按 106xx 业务码分支（不 collapse 到 10106）。
 *       framework4j ApiCode 没有这个段位，所以走 {@link #IamBizException(int, String)} 直接传原 code</li>
 * </ul>
 */
public class IamBizException extends ApiException {

    public IamBizException(ErrorCode ec) {
        this(ec, (Object[]) null);
    }

    public IamBizException(ErrorCode ec, Object... args) {
        super(resolveApiCode(ec), ec.formatMessage(args));
    }

    /**
     * 直接用 int code 构造 — 用于业务码段（106xx）保留原 code 不被 collapse。
     */
    public IamBizException(int code, String message) {
        super(code, message);
    }

    /**
     * 通用码段（10100-10404）走 framework4j ApiCode；业务码段（106xx）直接用 int code 保留。
     */
    private static int resolveApiCode(ErrorCode ec) {
        return switch (ec.getCode()) {
            case 10400 -> ApiCode.NOT_FOUND.getCode();
            case 10401 -> ApiCode.UNIQUE_CONFLICT.getCode();
            case 10402 -> ApiCode.STATE_CONFLICT.getCode();
            case 10101 -> ApiCode.PARAM_MISSING.getCode();
            case 10102 -> ApiCode.PARAM_FORMAT_ERROR.getCode();
            // 10601-10614 业务码段保留原 code，让前端按业务码分支
            default -> ec.getCode();
        };
    }
}