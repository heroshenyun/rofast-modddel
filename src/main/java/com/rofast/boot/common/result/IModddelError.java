package com.rofast.boot.common.result;


/**
 * 错误码规范：0=成功，2位服务号 + 2位模块或者功能 + 2位具体错误
 *
 * 业服务号：
 * 10-脚手架
 * 11-服务A
 * 12-服务B
 *
 * 模块：10代表脚手架，其他自定义
 *
 * 示例：
 * 0        全局成功
 * 100001   系统异常
 * 100002   参数校验失败
 * 110001   未登录/认证失败
 * 110003   权限不足
 */
public interface IModddelError {

    int code();

    String msg();
}
