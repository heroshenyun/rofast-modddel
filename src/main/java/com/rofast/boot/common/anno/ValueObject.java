package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The value object can be used to annotate either a normal class or the implementation class of memoryModddel in the
 * scaffolding. Tagging a common class can bring it into the scaffolding system.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValueObject {

    /**
     * This element is used to store the code of the model or value object. In the scaffolding, it is uniquely
     * identified based on the code.
     */
    String code();

    /**
     * This element is used to store the descriptive name of the model or value object.
     */
    String name();

}
