package com.rofast.boot.repository;

import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.tools.Convertor;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * SQL 方言静态解析入口：供静态工具、值对象、 polish 编译器等无法注入 Bean 的调用方使用。
 * <br/>
 * 解析顺序：静态接口注册表（@ModddelInterface 一接口一实现）→ 按 modelCode 创建实例并缓存；
 * 尚未注册任何实现时（如 Bootstrap 之前的静态场景、单元测试）回退内置 {@link MariaDialect} 单例。
 * <br/>
 * 方言实现必须无状态（见 {@link ISqlDialect} 契约），缓存实例可安全复用；
 * 测试清理环境状态时应一并清空本类缓存。
 */
public class SqlDialectResolver {

    private static final Map<String, ISqlDialect> CACHE = new ConcurrentHashMap<>();

    public static ISqlDialect dialect() {
        var modelCode = ModddelEnvironment.gainInterfaceModelCode(ISqlDialect.class);
        if (modelCode == null) {
            return FallbackHolder.INSTANCE;
        }
        return CACHE.computeIfAbsent(modelCode, code -> {
            var instance = Convertor.createInstance(code);
            if (instance == null) {
                throw new SystemException("找不到SQL方言实现类，该模型可能尚未注册：" + code);
            }
            return (ISqlDialect) instance;
        });
    }

    /** 延迟初始化持有者，避免类加载时就实例化兜底方言。 */
    private static class FallbackHolder {
        static final ISqlDialect INSTANCE = new MariaDialect();
    }
}