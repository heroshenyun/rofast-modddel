package com.rofast.boot.common.anno;

import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.http.support.RespFormat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface WebInterface {

    String name();

    RequestMethod method() default RequestMethod.POST;

    RespFormat resp() default RespFormat.NONE;

    String paramDesc() default "";

    String paramExample() default "";

    String respDesc() default "";

    String respExample() default "";

}
