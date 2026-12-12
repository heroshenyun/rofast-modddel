package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * This annotation is used to indicate that an interface class belongs to the model. The current scaffolding requires
 * an interface class that is annotated by this annotation, and can only be implemented by only one corresponding
 * implementation model class.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
public @interface ModddelInterface {


}
