package com.rofast.boot.common.anno.field;


import com.rofast.boot.common.enums.MetricType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface VectorField {

    String name();

    int dimension() default -1;

    MetricType metricType() default MetricType.COSINE;

    String refKey();
}