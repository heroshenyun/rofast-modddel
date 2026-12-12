package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface CurrencyField {

    boolean notEmpty() default false;

    String name();

    int decimal() default 2;

    boolean useDefault() default false;

    String defaultValue() default "0.00";


}
