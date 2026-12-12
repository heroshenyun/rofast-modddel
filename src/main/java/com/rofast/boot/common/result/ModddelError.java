package com.rofast.boot.common.result;


@SuppressWarnings({"unused"})
public enum ModddelError implements IModddelError {

    OK(0, "请求成功"),

    SYSTEM_ERROR(100001, "系统异常"),
    PARAM_LACK(100002, "参数不足"),
    PARAM_INVALID(100003, "参数校验失败"),
    OPERATION_NOT_ALLOWED(100004, "不允许的操作"),
    RESOURCE_EXISTS(100005, "资源已存在"),
    NOT_FOUND(100006, "资源不存在"),
    TOO_MANY_DATA(100007, "数据量过多"),
    NOT_IMPLEMENTED(100008, "功能未实现"),

    UNAUTHORIZED(100101, "未登录或认证失败"),
    TOKEN_EXPIRED(100102, "Token已过期"),

    FORBIDDEN(100103, "权限不足"),

    CODING_ERROR(100201, "代码逻辑异常"),
    CONFIG_ERROR(100202, "配置异常"),
    UNSUPPORTED_FIELD(100203, "不支持的字段"),
    UNSUPPORTED_METHOD(100204, "不支持的方法"),

    BAD_GATEWAY(990001, "网关响应无效"),
    ;

    private final int code;
    private final String msg;

    public int code() {
        return this.code;
    }

    public String msg() {
        return msg;
    }

    ModddelError(int code, String msg) {
        this.code = code;
        this.msg = msg;
    }

}
