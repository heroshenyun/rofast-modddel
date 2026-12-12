package com.rofast.boot.common.anno.field;

import com.rofast.boot.common.enums.TimeDefault;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface TimeField {
    String name();

    boolean notEmpty() default false;

    TimeDefault defaultValue() default TimeDefault.NONE;

}
