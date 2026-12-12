package com.rofast.boot.common.anno.field;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 多对多关系注解。
 * 用于标注 List 类型的字段，其元素为脚手架模型类。
 * refKey 必须指向本模型的一个 ListStrField，该 ListStrField 存储对方模型的 ID 列表。
 * 仅支持 respDesc 级联加载，不支持在表达式中进行级联条件查询。
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Many2Many {
    String name();
    String refKey();
}
