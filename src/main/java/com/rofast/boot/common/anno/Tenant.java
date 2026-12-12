package com.rofast.boot.common.anno;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 此注解用于标记模型是否参与多租户隔离。
 * 当全局配置 modddels.tenant.enabled=true 时生效：
 * - 未标注此注解 或 @Tenant(true)：模型自动注入 tenant_id 并参与租户隔离
 * - @Tenant(false)：模型不受租户隔离影响（适用于系统级配置表等共享数据）
 *
 * 当全局配置未开启时，此注解无效。
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface Tenant {

    /**
     * true 表示该模型参与租户隔离，false 表示排除。
     */
    boolean value() default true;
}
