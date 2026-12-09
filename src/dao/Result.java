package dao;

/**
 * 业务操作结果：区分失败原因，便于界面给出明确提示（而不是一句"操作失败"）。
 * 同时可携带一个附加数值（例如下架时自动拒绝的申请条数）。
 */
public final class Result {

    public enum Code {
        /** 成功 */
        OK,
        /** 记录不存在或已被删除 */
        NOT_FOUND,
        /** 操作者无权限（不是归属人 / 不是管理员 / 账号已停用） */
        FORBIDDEN,
        /** 状态已变化，操作被状态守卫拦截 */
        STATE_CHANGED,
        /** 重复操作（例如同一用户对同一物品已有待处理申请） */
        DUPLICATE,
        /** 数据本身不允许该操作（例如对失物登记提交认领） */
        INVALID
    }

    private static final Result OK = new Result(Code.OK, 0);

    private final Code code;
    private final int value;

    private Result(Code code, int value) {
        this.code = code;
        this.value = value;
    }

    public static Result ok() { return OK; }

    public static Result ok(int value) { return new Result(Code.OK, value); }

    public static Result of(Code code) { return new Result(code, 0); }

    public boolean isOk() { return code == Code.OK; }

    public Code code() { return code; }

    /** 附加数值（仅成功时有意义） */
    public int value() { return value; }

    /** 面向用户的中文原因说明 */
    public String message() {
        switch (code) {
            case OK:            return "操作成功";
            case NOT_FOUND:     return "记录不存在或已被删除";
            case FORBIDDEN:     return "没有权限执行该操作（可能不是发布者，或账号已停用）";
            case STATE_CHANGED: return "状态已发生变化，请刷新后重试";
            case DUPLICATE:     return "你已经提交过申请，请等待发布者处理";
            case INVALID:       return "当前数据不允许该操作";
            default:            return "操作失败";
        }
    }
}
