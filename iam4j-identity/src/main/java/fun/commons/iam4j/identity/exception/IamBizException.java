package fun.commons.iam4j.identity.exception;

import fun.commons.framework4j.api.ApiCode;
import fun.commons.framework4j.web.ApiException;
import fun.commons.iam4j.identity.dto.ErrorCode;

/**
 * IAM 业务异常 — 继承 framework4j 的 ApiException，由 GlobalExceptionHandler 统一映射为 ApiResponse.fail。
 *
 * <p>每个 ErrorCode 对应一个 ApiCode（10400→NOT_FOUND，10401→UNIQUE_CONFLICT，10402→STATE_CONFLICT，
 * 10101→PARAM_MISSING，10102→PARAM_FORMAT_ERROR，
 * 10602/10604/10605/10606/10607/10611/10613/10614→BUSINESS_RULE_ERROR）。
 */
public class IamBizException extends ApiException {

    public IamBizException(ErrorCode ec) {
        super(toApiCode(ec), ec.formatMessage(null));
    }

    public IamBizException(ErrorCode ec, Object... args) {
        super(toApiCode(ec), ec.formatMessage(args));
    }

    private static ApiCode toApiCode(ErrorCode ec) {
        return switch (ec.getCode()) {
            case 10400 -> ApiCode.NOT_FOUND;
            case 10401 -> ApiCode.UNIQUE_CONFLICT;
            case 10402 -> ApiCode.STATE_CONFLICT;
            case 10101 -> ApiCode.PARAM_MISSING;
            case 10102 -> ApiCode.PARAM_FORMAT_ERROR;
            default -> ApiCode.BUSINESS_RULE_ERROR;
        };
    }
}