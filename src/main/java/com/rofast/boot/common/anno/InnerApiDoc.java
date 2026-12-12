package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
public @interface InnerApiDoc {
    String insert() default "";

    String update() default "";

    String delete() default "";

    String selectByIds() default "";

    String modddel() default "";

    String ddl() default "";

    String api() default "";

    String list() default "";

    String polish() default "";

    String page() default "";

    //excel相关操作
    String importData() default "";
    String export() default "";
    String template() default "";
    String testData() default "";
    String testHead() default "";



}

