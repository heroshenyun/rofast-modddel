package com.rofast.boot.common.anno;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

/**
 * This annotation is used to indicate content that can be replaced in multiple languages.
 * When annotating a class, it means that the specified content in the entire class can be replaced in multiple
 * languages, and when annotating a method, it means that the specified content in the entire method can be replaced in
 * multiple languages.
 */
@Retention(RetentionPolicy.RUNTIME)
public @interface I18n {

    /**
     * This element is used to represent text content that can be replaced in multiple languages.
     */
    String[] value();

}
