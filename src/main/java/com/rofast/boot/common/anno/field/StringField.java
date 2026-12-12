package com.rofast.boot.common.anno.field;


import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 此注解用于标注 String 类型的字段,特别是当该字段是基于脚手架模型的字段时。
 * 脚手架将根据此注解处理其对应的字段。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface StringField {

    /**
     * 如果此元素设置为 true,则表示在模型的数据库插入/更新操作期间,此字段不能为空。
     */
    boolean notEmpty() default false;

    /**
     * 此元素用于保存字段的描述性文本。
     */
    String name();

    /**
     * 此元素用于指示是否使用默认值。
     * 如果设置为 true,则在数据库插入操作期间,当此字段为 null 时将使用默认值。
     */
    boolean useDefault() default false;

    /**
     * 此元素用于设置字段的默认值。
     * 当名为 'useDefault' 的元素为 true 时使用。
     */
    String defaultValue() default "";

    int length() default  255;

    Class<?> selection() default Object.class;

    String dict() default "";


}
