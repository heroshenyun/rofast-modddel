package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * This annotation is used to indicate whether the class is a model of the scaffolding architecture.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface DomainEntity {

    String code();

    String name();

    String table() default "";

    String categoryKey() default "";
    String sort() default "`crt_at` desc";

}
