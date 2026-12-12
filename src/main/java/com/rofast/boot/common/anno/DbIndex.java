package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据库索引注解，仅可用于普通字段（StringField、IntegerField、LongField等）。
 * 框架会根据字段类型自动推测索引类型：
 * - 普通字段 → NORMAL KEY
 * - One2One owning侧的refKey → UNIQUE KEY（自动推测，无需手动标注）
 * 
 * 注意：关系型字段（Many2One、One2Many、One2One）不可直接标注此注解，
 * 如需索引请将 @DbIndex 加在对应的 refKey 普通字段上。
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface DbIndex {
    boolean unique() default false;
}
