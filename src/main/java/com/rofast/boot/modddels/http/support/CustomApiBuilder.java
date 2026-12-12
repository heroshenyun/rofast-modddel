package com.rofast.boot.modddels.http.support;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.anno.*;
import com.rofast.boot.common.anno.*;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelParam;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;
import reactor.core.publisher.Flux;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.util.*;

@SuppressWarnings({"rawtypes", "unchecked"})
@Log4j2
class CustomApiBuilder {

    static void build(Class clazz, String modelCode, List<ModddelApi> apiList) {
        for (var method : clazz.getMethods()) {
            if (method.getParameterCount() > 1) continue;
            var anno = method.getAnnotation(WebInterface.class);
            if (anno == null) continue;
            var auth = method.getAnnotation(WebAuth.class);
            var comment = method.getAnnotation(Comment.class);

            boolean isSse = anno.method() == RequestMethod.SSE;
            boolean isWs = anno.method() == RequestMethod.WS;
            String apiPath;
            if (isSse) {
                apiPath = "/modddels/" + modelCode + "/stream/" + Tools.camelToKebab(method.getName());
            } else if (isWs) {
                apiPath = "/modddel-ws/" + modelCode + "/" + Tools.camelToKebab(method.getName());
            } else {
                apiPath = "/modddels/" + modelCode + "/" + Tools.camelToKebab(method.getName());
            }

            var api = new ModddelApi();
            api.setPath(apiPath);
            api.setName(anno.name());
            api.setType(ApiType.CUSTOMIZED.name());
            api.setCheckType(auth == null ? "LOGIN" : auth.checkType().name());
            api.setAllowUsers(auth == null ? "jwt" : String.join(",", auth.allowUser()));
            api.setHttpMethod(anno.method().name());
            api.setLimitPerMinute(auth == null ? -1 : auth.limitPerMinute());
            if (method.getParameterCount() == 0) {
                api.setParamType(ParamType.NONE.name());
                api.setParamDesc(List.of());
                api.setParamExample("");
            } else {
                setParam(anno, api, method, modelCode);
            }
            if (!isWs) {
                setResponse(anno, api, method, modelCode);
            } else {
                api.setRespType(ParamType.NONE.name());
            }
            api.setMethod(method);
            if (comment != null) {
                api.setComment(comment.value());
            }
            apiList.add(api);
        }
    }

    // ==================== 参数/返回值解析 ====================

    private static void setParam(WebInterface anno, ModddelApi api, Method method, String modelCode) {
        var paramClass = method.getParameterTypes()[0];
        if (paramClass.isAssignableFrom(List.class)) {
            var paramType = method.getGenericParameterTypes()[0];
            if (!(paramType instanceof ParameterizedType)) {
                throw new ConfigException("模型[" + modelCode + "] 方法[" + method.getName() + "] 参数使用了裸List类型，请指定泛型，例如 List<Xxx>");
            }
            ParameterizedType pType = (ParameterizedType) paramType;
            var itemType = pType.getActualTypeArguments()[0];
            paramClass = (Class<?>) itemType;
            if (Modddel.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.LIST_MODDDEL.name());
            } else if (Map.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.LIST_MAP.name());
            } else if (String.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.LIST_STRING.name());
            }
        } else {
            if (Modddel.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.MODDDEL.name());
            } else if (Map.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.MAP.name());
            } else if (String.class.isAssignableFrom(paramClass)) {
                api.setParamType(ParamType.STRING.name());
            } else if (paramClass.isArray() && paramClass.getComponentType() == byte.class) {
                api.setParamType(ParamType.BINARY.name());
            }
        }
        IReadOnlyDefine define = null;
        if (Tools.eq(api.getParamType(), ParamType.LIST_MODDDEL, ParamType.MODDDEL)) {
            define = gainDefine(paramClass);
        }
        api.setParamDesc(parseDescToParams(anno.paramDesc(), define, api.getPath()));
        String userParamExample = anno.paramExample();
        if (Tools.isEmpty(userParamExample)) {
            if (Tools.eq(api.getHttpMethod(), RequestMethod.GET.name(), RequestMethod.DELETE.name())) {
                api.setParamExample(buildQueryStringExample(api.getParamDesc()));
            } else {
                api.setParamExample(buildFieldExample(api.getParamDesc()));
            }
        } else {
            api.setParamExample(userParamExample);
        }
        if (Tools.eq(api.getParamType(), ParamType.LIST_MODDDEL, ParamType.MODDDEL)) {
            if (define == null) return;
            api.setParamCode(define.getModelCode());
            if (api.getParamDesc() == null || api.getParamDesc().isEmpty()) {
                api.setParamDesc(ApiBuilder.getFieldDesc(null, define, null, "定制:" + api.getPath(), ""));
            }
        }
    }

    private static void setResponse(WebInterface anno, ModddelApi api, Method method, String modelCode) {
        var returnType = method.getGenericReturnType();
        java.lang.reflect.Type innerType;

        if (returnType instanceof ParameterizedType pt &&
                pt.getRawType() == Flux.class) {
            innerType = pt.getActualTypeArguments()[0];
        } else {
            innerType = returnType;
        }

        if (!(innerType instanceof ParameterizedType)) {
            throw new ConfigException("模型[" + modelCode + "] 方法[" + method.getName() + "] 返回值类型[" +
                    returnType.getTypeName() + "]不是参数化类型，请使用泛型，例如 Result<Xxx> 或 Flux<Result<Xxx>>");
        }
        ParameterizedType pType = (ParameterizedType) innerType;
        var itemType = pType.getActualTypeArguments()[0];
        switch (anno.resp()) {
            case NONE -> api.setRespType(ParamType.NONE.name());
            case DATA -> {
                if (itemType.getTypeName().startsWith("java.util.Map")) {
                    api.setRespType(ParamType.MAP.name());
                } else if (itemType.getTypeName().startsWith("java.lang.String")) {
                    api.setRespType(ParamType.STRING.name());
                } else if (Modddel.class.isAssignableFrom((Class) itemType)) {
                    api.setRespType(ParamType.MODDDEL.name());
                }
            }
            case LIST -> {
                if (itemType.getTypeName().startsWith("java.util.Map")) {
                    api.setRespType(ParamType.LIST_MAP.name());
                } else if (itemType.getTypeName().startsWith("java.lang.String")) {
                    api.setRespType(ParamType.LIST_STRING.name());
                } else if (Modddel.class.isAssignableFrom((Class) itemType)) {
                    api.setRespType(ParamType.LIST_MODDDEL.name());
                }
            }
        }
        var respDescStr = anno.respDesc();
        IReadOnlyDefine define = null;
        if (Tools.eq(api.getRespType(), ParamType.LIST_MODDDEL, ParamType.MODDDEL)) {
            define = gainDefine((Class<?>) itemType);
        }
        api.setRespDesc(parseDescToParams(respDescStr, define, api.getPath()));
        boolean isList = Tools.eq(api.getRespType(), RespFormat.LIST);
        String userExample = anno.respExample();
        if (Tools.isEmpty(userExample)) {
            if(api.getPath().equals("/modddels/trained-model/search")) {
                System.out.println("here");
            }
            api.setRespExample(buildDefaultRespExample(api.getRespDesc(), isList));
        } else {
            api.setRespExample(wrapExampleInResultIfNeeded(userExample, isList));
        }
        if (Tools.eq(api.getRespType(), ParamType.LIST_MODDDEL, ParamType.MODDDEL)) {
            if (define == null) return;
            api.setRespCode(define.getModelCode());
            if (api.getRespDesc() == null || api.getRespDesc().isEmpty()) {
                api.setRespDesc(ApiBuilder.getFieldDesc(null, define, null, "定制:" + api.getPath(), ""));
            }
        }
    }

    // ==================== 辅助方法 ====================



    private static List<ModddelParam> parseDescToParams(String desc, IReadOnlyDefine define, String apiContext) {
        if (Tools.isEmpty(desc)) {
            return List.of();
        }
        if (desc.trim().startsWith("[")) {
            try {
                return JSONArray.parseArray(desc, ModddelParam.class);
            } catch (Exception e) {
                log.warn("paramDesc/respDesc JSON解析失败,怀疑json格式出错: " + desc);
                throw  e;
            }
        }
        if (define == null) return null;
        var allFields = ApiBuilder.getAllFields(desc);
        var apiCtx = apiContext != null ? apiContext : define.getModelCode();
        return ApiBuilder.getFieldDesc(allFields, define, null, "定制:" + apiCtx , null);
    }



    private static IReadOnlyDefine gainDefine(Class<?> paramClass) {
        String modelCode = null;
        var vo = paramClass.getAnnotation(ValueObject.class);
        if (vo != null) {
            modelCode = vo.code();
        } else {
            var domain = paramClass.getAnnotation(DomainEntity.class);
            if (domain != null) {
                modelCode = domain.code();
            }
        }
        if (modelCode == null) return null;
        return ModddelEnvironment.gainModel(modelCode);
    }



    private static String buildDefaultRespExample(List<ModddelParam> params, boolean isList) {
        var res  = new Result<>();
        res.setCode(ModddelError.OK.code());
        res.setMessage("成功");
        var data = buildFieldMap(params);
        if(isList) {
            res.setList(List.of(data));
        } else {
            res.setData(data);
        }
        return JSONObject.toJSONString(res);
    }

    private static Map<String, Object> buildFieldMap(List<ModddelParam> params) {
        var data = new HashMap<String, Object>();
        if (params != null && !params.isEmpty()) {
            for (var param : params) {
                var fs = param.getField().split("\\.");
                Object curObj = data;
                var fail = false;
                for (var i = 0; i < fs.length - 1; i++) {
                    curObj = ((Map<String, Object>) curObj).get(fs[i]);
                    if (curObj == null) {
                        log.info("构建默认值的时候，上层字段不存在，怀疑文档配置错误: " + param.getField() + ", 如果想要生成调用示范，请逐层配置，例如字段 user.school.name之前，需要配置user,user.school; 当然简写模式会自动拆解");
                        fail = true;
                        break;
                    }
                    if (curObj instanceof List list) {
                        if (list.isEmpty()) {
                            log.info("构建默认值的时候，字段不存在，怀疑文档配置错误: " + param.getField() + ", 如果想要生成调用示范，请逐层配置，例如字段 user.school.name之前，需要配置user,user.school; 当然简写模式会自动拆解");
                            fail = true;
                            break;
                        }
                        curObj = list.get(0);
                    }
                }
                if (fail) {
                    break;
                }
                var finalF = fs[fs.length - 1];
                var obj = ((Map<String, Object>) curObj);
                obj.put(finalF, ApiBuilder.buildExampleTypedValue(param));
            }
        }
        return data;
    }

    private static String buildFieldExample(List<ModddelParam> params) {
        var data = buildFieldMap(params);
        if (data.isEmpty()) {
            return "";
        }
        return JSONObject.toJSONString(data);
    }

    private static String buildQueryStringExample(List<ModddelParam> params) {
        if (params == null || params.isEmpty()) {
            return "";
        }
        for (var param : params) {
            if (param.getField().contains(".")) {
                throw new ConfigException("GET/DELETE接口不支持多层嵌套参数: " + param.getField() + "，请将参数扁平化");
            }
        }
        var sb = new StringBuilder();
        for (var param : params) {
            if (sb.isEmpty()) {
                sb.append("?");
            } else {
                sb.append("&");
            }
            sb.append(param.getField()).append("=");
            String exampleVal = param.getExampleValue();
            sb.append(exampleVal != null ? exampleVal : "");
        }
        return sb.toString();
    }

    private static String wrapExampleInResultIfNeeded(String example, boolean isList) {
        String trimmed = example.trim();
        try {
            if (trimmed.startsWith("{")) {
                JSONObject obj = JSONObject.parseObject(trimmed);
                if (obj.containsKey("code") && obj.containsKey("message")) {
                    return example;
                }
                Result<Object> result = isList
                        ? Result.okWithList(List.of(obj))
                        : Result.okWithObj(obj);
                return JSONObject.toJSONString(result);
            } else if (trimmed.startsWith("[")) {
                JSONArray arr = JSONArray.parseArray(trimmed);
                Result<Object> result = Result.okWithList(arr);
                return JSONObject.toJSONString(result);
            }
        } catch (Exception e) {
            log.warn("respExample解析失败，保持原值: " + e.getMessage());
        }
        return example;
    }
}
