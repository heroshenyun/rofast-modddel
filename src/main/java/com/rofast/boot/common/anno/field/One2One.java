package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 此注解用于标注类型为脚手架模型类的字段。
 * 如果字段使用此注解,则当前模型与字段实例形成数据库逻辑上的一对一关系,
 * 该字段表示与当前模型实例排他性对应的另一个模型实例。
 * <br/>
 * refKey: 外键列名,双方声明时必须写同一个值。
 * <br/>
 * owning: 外键是否存储在本表。双方必须一真一假;若单方声明则必须为true。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface One2One {
    String name();
    String refKey();
    boolean owning() default true;
}
