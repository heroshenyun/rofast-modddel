package com.rofast.boot.common.anno;

import com.rofast.boot.modddels.http.support.AuthOption;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * http接口鉴权， 默认是 admin，登录，无次数限制
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface WebAuth {

    AuthOption checkType() default AuthOption.LOGIN;

    String[] allowUser() default "jwt";

    int limitPerMinute() default  -1;




}
