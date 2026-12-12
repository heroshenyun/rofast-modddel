package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 此注解用于标注类型为 List 的字段,其元素为脚手架模型类。
 * 如果字段使用此注解,则当前模型与字段实例形成数据库逻辑上的一对多关系,
 * 该字段表示与当前模型实例对应的多个其他模型实例。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface One2Many {
    /**
     * 此元素用于保存字段的描述性文本。
     */
    String name();

    /**
     * 此元素用于描述对应的外键,即根据哪个字段等于其ID来查询与模型实例对应的多个模型实例。
     */
    String refKey();


}
