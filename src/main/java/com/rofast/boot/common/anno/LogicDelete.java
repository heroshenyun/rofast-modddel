package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * This annotation indicates whether the model performs a logical deletion in the database or a complete deletion
 * when performing a del_at database operation.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface LogicDelete {

    /**
     * This element indicates whether the deletion operation is a logical deletion.
     * The default value is 'true' means logical deletion.
     */
    boolean value() default true;
}
