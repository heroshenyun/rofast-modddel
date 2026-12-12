package com.rofast.boot.common.anno;

import com.rofast.boot.modddels.env.support.IdSource;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标注在 String id 字段上，声明该模型的 ID 策略配置。
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Id {

    String name() default "ID";

    IdSource from() default IdSource.SNOWFLAKE;

    // 号段模式专用，步长
    long step() default 10L;

    // 号段模式/redis自增专用，前缀
    String prefix() default "";

    // 号段模式/redis自增专用专用，是否保留前缀
    boolean keepPrefix() default false;

    // redis自增/号段模式专用，ID定长补零位数，0表示不补零
    int padLength() default 0;
}
