package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 此注解用于标注类型为脚手架模型类的字段。
 * 如果字段使用此注解,则当前模型与字段实例形成数据库逻辑上的多对一关系,
 * 此字段表示与当前模型实例对应的其他模型实例。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Many2One {
    /**
     * 此元素用于保存字段的描述性文本。
     */
    String name();

    /**
     * 此元素用于描述对应的外键,即根据自身的哪个字段查询与对应模型ID相等的实例。
     */
    String refKey();

}
