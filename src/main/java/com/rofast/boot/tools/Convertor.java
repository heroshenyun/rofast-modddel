package com.rofast.boot.tools;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.http.support.ParamType;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;

import java.lang.reflect.InvocationTargetException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;


@Log4j2
@Component
@SuppressWarnings({"rawtypes", "unchecked"})
public class Convertor {

    private static final Map<String, Class> clazzMap = new ConcurrentHashMap<>();

    public static void registerClazz(String modelCode, Class clazz) {
        clazzMap.put(modelCode, clazz);
    }

    private static Class gainClazz(String modelCode) {
        return clazzMap.get(modelCode);
    }

    public static List<Class> gainAllClasses() {
        return new ArrayList<>(clazzMap.values());
    }

    // ==================== HTTP 参数解析 ====================

    public static Object parsePostParam(String paramType, String modelCode, String requestBody) {
        if (Tools.isEmpty(paramType) || Tools.isEmpty(requestBody)) return null;
        ParamType pt = ParamType.valueOf(paramType);
        return switch (pt) {
            case LIST_MODDDEL -> {
                if (Tools.isEmpty(modelCode)) throw new RuntimeException("LIST_MODDDEL类型需要指定modelCode");
                var list = JSONObject.parseArray(requestBody, Map.class);
                yield list.stream().map(m -> toModddel(modelCode, m)).collect(Collectors.toList());
            }
            case LIST_MAP -> JSONObject.parseArray(requestBody, Map.class);
            case LIST_STRING -> JSONObject.parseArray(requestBody, String.class);
            case MODDDEL -> {
                if (Tools.isEmpty(modelCode)) throw new RuntimeException("MODDDEL类型需要指定modelCode");
                yield toModddel(modelCode, JSONObject.parseObject(requestBody));
            }
            case MAP -> JSONObject.parseObject(requestBody, Map.class);
            case STRING -> requestBody;
            default -> throw new RuntimeException("POST/PUT请求不支持" + pt + "类型参数");
        };
    }

    public static Object parseGetParam(String paramType, String modelCode, Map<String, Object> paramMap) {
        if (Tools.isEmpty(paramType)) return paramMap;
        ParamType pt = ParamType.valueOf(paramType);
        return switch (pt) {
            case MODDDEL -> {
                if (Tools.isEmpty(modelCode)) throw new RuntimeException("MODDDEL类型需要指定modelCode");
                yield toModddel(modelCode, paramMap);
            }
            case MAP, NONE, STREAM -> paramMap;
            default -> throw new RuntimeException("GET/DELETE请求不支持" + pt + "类型参数");
        };
    }

    // ==================== 实例创建 ====================

    public static Modddel createInstance(String modelCode) {
        var clazz = gainClazz(modelCode);
        if (clazz == null) return null;
        try {
            return (Modddel) clazz.getConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException("创建模型实例失败, modelCode:" + modelCode + ", class:" + clazz.getName(), e);
        }
    }

    // ==================== 1. Modddel → Map ====================

    public static Map<String, Object> toMap(Modddel modddel) {
        if (modddel == null) return null;
        var res = new HashMap<String, Object>();
        for (var field : modddel.gainModel().getFieldMap().values()) {
            var value = modddel.callGetter(field.getKey());
            if (value != null) {
                res.put(field.getKey(), value);
            }
        }
        return res;
    }

    // ==================== 2. List<Modddel> → List<Map> ====================

    public static List<Map<String, Object>> toMapList(List<? extends Modddel> modddels) {
        if (modddels == null) return null;
        return modddels.stream().map(Convertor::toMap).collect(Collectors.toList());
    }

    // ==================== 3. Map → Modddel ====================

    public static <T extends Modddel> T toModddel(String modelCode, Map<String, Object> map) {
        if (map == null) return null;
        var define = ModddelEnvironment.gainModel(modelCode);
        if (define == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        var clazz = gainClazz(modelCode);
        if (clazz == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        try {
            return (T) toModddel(clazz, define, map);
        } catch (Exception e) {
            log.error("mapToModddel报错：", e);
            throw new RuntimeException(e);
        }
    }

    public static <T extends Modddel> T toModddel(Class<T> clazz, IReadOnlyDefine define, Map param)
            throws NoSuchMethodException, InvocationTargetException, InstantiationException, IllegalAccessException {
        var newParam = clazz.getConstructor().newInstance();
        for (var field : define.getFieldMap().values()) {
            InjectTools.callSetter(field, newParam, param, false);
        }
        return newParam;
    }

    // ==================== 4. List<Map> → List<Modddel> ====================

    public static <T extends Modddel> List<T> toModddelList(String modelCode, List<Map<String, Object>> maps) {
        if (maps == null) return null;
        return maps.stream().map(m -> (T) toModddel(modelCode, m)).collect(Collectors.toList());
    }

    // ==================== 5. Modddel → JSON String ====================

    public static String toJson(Modddel modddel) {
        if (modddel == null) return null;
        return JSON.toJSONString(modddel);
    }

    // ==================== 6. List<Modddel> → JSON String ====================

    public static String toJson(List<? extends Modddel> modddels) {
        if (modddels == null) return null;
        return JSON.toJSONString(modddels);
    }

    // ==================== 7. JSON String → Modddel ====================

    public static <T extends Modddel> T toModddel(String modelCode, String json) {
        if (json == null) return null;
        var clazz = gainClazz(modelCode);
        if (clazz == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        return (T) JSONObject.parseObject(json, clazz);
    }

    // ==================== 8. JSON String → List<Modddel> ====================

    public static <T extends Modddel> List<T> toModddelList(String modelCode, String json) {
        if (json == null) return null;
        var clazz = gainClazz(modelCode);
        if (clazz == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        return JSONObject.parseArray(json, clazz);
    }

    // ==================== 内部使用：DB Map → Modddel（snake_case键） ====================

    public static <T extends Modddel> T dbToModddel(String modelCode, Map<String, Object> dbMap) {
        if (dbMap == null) return null;
        var define = ModddelEnvironment.gainModel(modelCode);
        if (define == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        var clazz = gainClazz(modelCode);
        if (clazz == null) {
            throw new RuntimeException("模型不存在: " + modelCode);
        }
        try {
            var newParam = (T)clazz.getConstructor().newInstance();
            for (var field : define.getFieldMap().values()) {
                InjectTools.callSetter(field, newParam, dbMap, true);
            }
            return newParam;
        } catch (Exception e) {
            log.error("dbMapToModddel报错：", e);
            throw new RuntimeException(e);
        }
    }

    public static <T extends Modddel> List<T> dbToModddelList(String modelCode, List<Map<String, Object>> dbMaps) {
        if (dbMaps == null) return null;
        return dbMaps.stream().map(m -> (T) dbToModddel(modelCode, m)).collect(Collectors.toList());
    }

    // ==================== 实例复制 ====================

    public static <T extends Modddel> Modddel<T> copy(Modddel<T> copyFrom) {
        try {
            return copyFrom.clone();
        } catch (CloneNotSupportedException e) {
            log.error("copy报错：", e);
            throw new RuntimeException(e);
        }
    }
}
