package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ModddelExcel {
    String sheetName() default "0";

    int titleRow() default 1;

    int sheetBatch() default  100;

    int errorCounts() default  10;

}
