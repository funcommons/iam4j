package fun.commons.iam4j.identity.dto;

/**
 * 业务错误码 — 对齐 [iam4j-identity接口设计.md] §5.1 通用 + §5.2 业务自定义。
 */
public enum ErrorCode {

    SUCCESS(0, "success"),

    REQUIRED_MISSING(10101, "{field}不能为空"),
    FORMAT_INVALID(10102, "{field}格式不正确"),

    NOT_FOUND(10400, "{resource}不存在"),
    UNIQUE_CONFLICT(10401, "{field}已存在"),
    STATE_CONFLICT(10402, "当前状态不允许此操作: {resource}"),

    OVER_BIND_LIMIT(10607, "超过该平台最大绑定数"),
    USER_NOT_REGISTERED(10611, "该手机号未注册"),
    MERGE_CONFLICT(10613, "存在数据冲突，请检查 conflict_strategy"),
    MERGE_PRECONDITION(10614, "被合并用户有待处理的实名变更/邀请"),

    // ACCOUNT / REALNAME / MEMBERSHIP 域（v1.1.0+）
    CREDIT_NO_CONFLICT(10602, "该证件号已实名"),
    ALREADY_ENTERPRISE(10604, "账户已是企业号"),
    NOT_REAL_NAMED(10605, "操作人未实名"),
    PENDING_CHANGE_EXISTS(10606, "已有待审批的变更"),
    ACCOUNT_NOT_ENTERPRISE(10603, "账户非企业号"),

    INTERNAL_ERROR(10900, "系统内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }

    public String formatMessage(Object... args) {
        if (args == null || args.length == 0) return message;
        String result = message;
        for (Object arg : args) {
            result = result.replaceFirst("\\{[^}]+}", String.valueOf(arg));
        }
        return result;
    }
}