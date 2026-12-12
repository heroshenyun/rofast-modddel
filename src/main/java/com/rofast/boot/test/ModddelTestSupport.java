package com.rofast.boot.test;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.SpringUtils;

import java.util.HashMap;
import java.util.Map;

@SuppressWarnings({"rawtypes"})
public abstract class ModddelTestSupport {

    protected ModddelEnvironment env;

    private final Map<String, Class> savedClazzMap = new HashMap<>();

    @SuppressWarnings("unchecked")
    private Map<String, Class> getClazzMap() {
        return (Map<String, Class>) getStaticField(Convertor.class, "clazzMap");
    }

    protected void overrideClazz(String modelCode, Class<?> testClazz) {
        var clazzMap = getClazzMap();
        savedClazzMap.put(modelCode, clazzMap.get(modelCode));
        clazzMap.put(modelCode, testClazz);
    }

    protected void restoreAll() {
        var clazzMap = getClazzMap();
        for (var entry : savedClazzMap.entrySet()) {
            if (entry.getValue() == null) {
                clazzMap.remove(entry.getKey());
            } else {
                clazzMap.put(entry.getKey(), entry.getValue());
            }
        }
        savedClazzMap.clear();
    }

    protected <T extends Modddel> void registerModel(Class<T> clazz) {
        if (env == null) {
            env = new ModddelEnvironment();
        }
        env.register(clazz);
    }

    /**
     * 直接向静态 modelMap 注入模型定义（绕过类扫描/注册流程），供无 Spring 上下文的单测构造关系模型。
     */
    @SuppressWarnings("unchecked")
    protected void putModelDefine(String modelCode, ModddelDefine define) {
        try {
            var field = ModddelEnvironment.class.getDeclaredField("modelMap");
            field.setAccessible(true);
            ((Map<String, ModddelDefine>) field.get(null)).put(modelCode, define);
        } catch (Exception e) {
            throw new RuntimeException("注入模型定义失败: " + modelCode, e);
        }
    }

    protected void clearEnvState() {
        clearStaticMap("com.rofast.boot.env.ModddelEnvironment", "modelMap");
        clearStaticMap("com.rofast.boot.env.ModddelEnvironment", "interfaceMap");
        clearStaticMap("com.rofast.boot.repository.SqlDialectResolver", "CACHE");
        clearMemoryRepository();
        resetStaticField("com.rofast.boot.env.ModddelEnvironment", "ready", false);
        resetStaticField("com.rofast.boot.env.ModddelEnvironment", "entityCount", 0);
        resetStaticField("com.rofast.boot.env.ModddelEnvironment", "valueObjectCount", 0);
        getClazzMap().clear();
        savedClazzMap.clear();
        env = null;
    }

    /**
     * 清空 MemoryRepository 的静态内存数据（单层/双层），避免测试间数据串扰。
     */
    protected void clearMemoryRepository() {
        clearStaticMap("com.rofast.boot.repository.MemoryRepository", "memory1");
        clearStaticMap("com.rofast.boot.repository.MemoryRepository", "memory2");
    }

    protected void initEmptySpringContext() {
        initEmptySpringContext(java.util.Map.of());
    }

    /**
     * 初始化代理 Spring 上下文，getProperty 从预置属性表取值，其余方法返回空/null。
     */
    protected void initEmptySpringContext(Map<String, String> props) {
        try {
            var ctxField = SpringUtils.class.getDeclaredField("applicationContext");
            ctxField.setAccessible(true);
            if (ctxField.get(null) == null) {
                var envProxy = java.lang.reflect.Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class[]{org.springframework.core.env.Environment.class},
                        (proxy, method, args) -> {
                            if ("getProperty".equals(method.getName())) return props.get((String) args[0]);
                            if (method.getReturnType() == boolean.class) return false;
                            return null;
                        }
                );
                var ctxProxy = java.lang.reflect.Proxy.newProxyInstance(
                        getClass().getClassLoader(),
                        new Class[]{org.springframework.context.ApplicationContext.class},
                        (proxy, method, args) -> {
                            if ("getEnvironment".equals(method.getName())) return envProxy;
                            if ("getBeanNamesForType".equals(method.getName())) return new String[0];
                            return null;
                        }
                );
                ctxField.set(null, ctxProxy);
            }
        } catch (Exception e) {
            throw new RuntimeException("初始化空Spring上下文失败", e);
        }
    }

    protected void destroySpringContext() {
        try {
            var ctxField = SpringUtils.class.getDeclaredField("applicationContext");
            ctxField.setAccessible(true);
            ctxField.set(null, null);
        } catch (Exception e) {
            throw new RuntimeException("销毁Spring上下文失败", e);
        }
    }

    private void clearStaticMap(String className, String fieldName) {
        try {
            var clazz = Class.forName(className);
            var field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);
            ((Map<?, ?>) field.get(null)).clear();
        } catch (Exception e) {
            throw new RuntimeException("清理静态Map失败: " + className + "." + fieldName, e);
        }
    }

    protected void resetStaticField(String className, String fieldName, Object value) {
        try {
            var clazz = Class.forName(className);
            var field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(null, value);
        } catch (Exception e) {
            throw new RuntimeException("重置静态字段失败: " + className + "." + fieldName, e);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T getStaticField(Class<?> clazz, String fieldName) {
        try {
            var field = clazz.getDeclaredField(fieldName);
            field.setAccessible(true);
            return (T) field.get(null);
        } catch (Exception e) {
            throw new RuntimeException("获取静态字段失败: " + clazz.getName() + "." + fieldName, e);
        }
    }
}
