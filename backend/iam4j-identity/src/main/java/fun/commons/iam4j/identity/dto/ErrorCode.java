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
    SYSTEM_ROLE_NOT_DELETABLE(10608, "系统内置角色不可删除"),
    OWNER_NOT_REMOVABLE(10609, "账户所有者不可直接移除，请先变更所有者"),
    LEGAL_PERSON_NOT_REMOVABLE(10610, "法人不可直接移除，请先变更法人"),
    USER_NOT_REGISTERED(10611, "该手机号未注册"),
    MEMBER_QUOTA_EXCEEDED(10612, "超过账户最大成员数"),
    MERGE_CONFLICT(10613, "存在数据冲突，请检查 conflict_strategy"),
    MERGE_PRECONDITION(10614, "被合并用户有待处理的实名变更/邀请"),

    // ACCOUNT / REALNAME / MEMBERSHIP 域（v1.1.0+）
    ID_NO_CONFLICT(10601, "该身份证号已被使用"),
    CREDIT_NO_CONFLICT(10602, "该证件号已实名"),
    ACCOUNT_NOT_ENTERPRISE(10603, "账户非企业号"),
    ALREADY_ENTERPRISE(10604, "账户已是企业号"),
    NOT_REAL_NAMED(10605, "操作人未实名"),
    PENDING_CHANGE_EXISTS(10606, "已有待审批的变更"),
    REAL_NAME_NOT_REVOKABLE(10615, "实名完成后不可撤销"),

    INTERNAL_ERROR(10900, "系统内部错误");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }

    /**
     * 按顺序替换 {placeholder} — 支持多个不同占位符（P1-4 修复：原 replaceFirst 只替换第一个匹配）。
     * <p>调用方传参顺序需与占位符出现顺序一致：formatMessage("用户", "角色") 对 "{resource}不可操作: {target}"。
     */
    public String formatMessage(Object... args) {
        if (args == null || args.length == 0) return message;
        String result = message;
        int argIdx = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\{[^}]+}").matcher(message);
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (m.find() && argIdx < args.length) {
            sb.append(message, last, m.start());
            sb.append(args[argIdx]);
            last = m.end();
            argIdx++;
        }
        sb.append(message, last, message.length());
        return sb.toString();
    }
}