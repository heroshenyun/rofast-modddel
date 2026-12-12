package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface ListStrField {

    boolean notEmpty() default false;

    String name();

    boolean useDefault() default false;

    String defaultValue() default "";

    int length() default  255;

    Class<?> selection() default Object.class;

    String dict() default "";
}
