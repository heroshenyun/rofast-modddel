package com.rofast.boot.modddels.http.support;

import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.ModddelType;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelParam;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;

import java.util.*;

@SuppressWarnings({"rawtypes", "unchecked"})
@Log4j2
public class ApiBuilder {

    public static List<ModddelApi> build(Class clazz) {
        var apis = new ArrayList<ModddelApi>();
        String modelCode = ModddelEnvironment.getModelCode(clazz);
        IReadOnlyDefine define = ModddelEnvironment.gainModel(modelCode);
        if (define == null) return apis;

        if (ModddelType.VALUE_OBJECT.name().equals(define.getType())) {
            InnerApiBuilder.buildForValueObject(clazz, define, modelCode, apis);
        } else {
            InnerApiBuilder.build(clazz, define, modelCode, apis);
        }
        CustomApiBuilder.build(clazz, modelCode, apis);
        return apis;
    }

    public static List<ModddelApi> buildFromDefine(IReadOnlyDefine define) {
        var apis = new ArrayList<ModddelApi>();
        String modelCode = define.getModelCode();
        Class clazz = null;
        try {
            var env = SpringUtils.getBean(IModddelEnvironment.class);
            clazz = env.env(modelCode).getClass();
        } catch (Exception ignored) {
        }

        if (ModddelType.VALUE_OBJECT.name().equals(define.getType())) {
            InnerApiBuilder.buildForValueObject(clazz, define, modelCode, apis);
        } else {
            InnerApiBuilder.build(clazz, define, modelCode, apis);
        }
        return apis;
    }

    public static List<ModddelParam> getFieldDesc(List<String> needFields, IReadOnlyDefine define, List<ModddelParam> moreFields, String apiContext, String idMemo) {
        List<ModddelParam> params = new LinkedList<>();

        List<String> directNeedFields = null;
        List<String> cascadeNeedFields = null;
        if (needFields != null) {
            directNeedFields = new ArrayList<>();
            cascadeNeedFields = new ArrayList<>();
            for (String f : needFields) {
                if (f.contains(".")) {
                    cascadeNeedFields.add(f.trim());
                } else {
                    directNeedFields.add(f.trim());
                }
            }
        }

        var fields = new ArrayList<IReadOnlyField>(define.getFieldMap().values());
        fields.sort((a, b) -> a.getIndex() - b.getIndex());
        for (var field : fields) {
            var skip = Arrays.asList("crtId", "crtBy", "crtAt", "updId", "updBy", "updAt", "delAt");
            boolean isCustomApi = apiContext != null && apiContext.startsWith("定制");
            if (!isCustomApi && skip.contains(field.getKey())) {
                continue;
            }
            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                continue;
            }
            if (directNeedFields != null && !directNeedFields.contains(field.getKey())) {
                continue;
            }
            var param = new ModddelParam();
            param.setField(field.getKey());
            param.setType(parseParamType(FieldType.valueOf(field.getFieldType()), field.getRefModel()));
            param.setName(field.getName());
            param.setExampleValue(parseExampleValue(field));
            param.setMemo(buildMemo(define, field, idMemo));

            params.add(param);
        }

        if (cascadeNeedFields != null) {
            for (String cascadePath : cascadeNeedFields) {
                ModddelParam cascadeParam = resolveCascadeFieldDescAsParam(cascadePath, define, apiContext);
                if (cascadeParam != null) {
                    params.add(cascadeParam);
                }
            }
        }

        if (moreFields != null) {
            params.addAll(moreFields);
        }
        return params;
    }

    private static String parseParamType(FieldType type, String modelCode) {
        return switch (type) {
            case StringField -> "string";
            case IntegerField, LongField -> "int";
            case DoubleField, CurrencyField-> "float";
            case BooleanField -> "boolean";
            case TimeField -> "string(格式化时间字符串)";
            case ListStrField -> "array<string>";
            case One2Many, Many2Many, ListField -> "array";
            case One2One,Many2One,ObjectField -> "object";
            case VectorField -> throw new ConfigException("向量字段不允许通过API直接暴露，请使用嵌入模型内部生成");
        };
    }

    public static String parseExampleValue(IReadOnlyField field) {
        if(field.getKey().contains("Id") || field.getKey().startsWith("id")) {
            return "-10086";
        }
        if(Tools.toBoolean(field.getUseDefault(), false)) {
            return field.getDefaultValue() + "";
        }
        if(field.getSelections()!= null ) {
            return field.getSelections().get(0).getValue() + "";
        }
        return switch (FieldType.valueOf(field.getFieldType())) {
            case StringField -> field.getName();
            case IntegerField -> "-100";
            case LongField -> "-10000";
            case DoubleField, CurrencyField -> "0.0";
            case BooleanField -> "false";
            case ListStrField -> "['1','2','3']";
            case One2One, Many2One, ObjectField -> "{}";
            case One2Many, Many2Many, ListField -> "[{}]";
            case TimeField -> "2026-07-22T12:15:43.806";
            case VectorField -> throw new ConfigException("向量字段不允许通过API直接暴露，请使用嵌入模型内部生成");

        };
    }

    private static ModddelParam resolveCascadeFieldDescAsParam(String cascadePath, IReadOnlyDefine rootDefine, String apiContext) {
        String[] parts = cascadePath.split("\\.");
        IReadOnlyDefine curDefine = rootDefine;
        StringBuilder pathNameBuilder = new StringBuilder();

        for (int i = 0; i < parts.length - 1; i++) {
            IReadOnlyField relField = curDefine.getFieldMap().get(parts[i]);
            if (relField == null) {
                log.warn("respDesc级联解析失败: API[{}], 模型[{}]不存在字段[{}], 级联路径:{}",
                        apiContext, curDefine.getModelCode(), parts[i], cascadePath);
                return null;
            }
            String ft = relField.getFieldType();
            if (!Tools.eq(ft, FieldType.Many2One, FieldType.One2One, FieldType.One2Many, FieldType.Many2Many, FieldType.ObjectField, FieldType.ListField)) {
                log.warn("respDesc级联解析失败: API[{}], 字段[{}]不是关系型字段(实际类型:{}),无法级联, 级联路径:{}",
                        apiContext, parts[i], ft, cascadePath);
                throw new RuntimeException("字段[" + parts[i] + "]不是关系型字段(实际类型:" + ft + ")，无法级联");
            }
            if (!pathNameBuilder.isEmpty()) {
                pathNameBuilder.append(".");
            }
            pathNameBuilder.append(relField.getName());

            IReadOnlyDefine nextDefine = ModddelEnvironment.gainModel(relField.getRefModel());
            if (nextDefine == null) {
                log.warn("respDesc级联解析失败: API[{}], 字段[{}]关联模型不存在:{}, 级联路径:{}",
                        apiContext, relField.getKey(), relField.getRefModel(), cascadePath);
                return null;
            }
            curDefine = nextDefine;
        }

        String lastKey = parts[parts.length - 1];
        IReadOnlyField targetField = curDefine.getFieldMap().get(lastKey);
        if (targetField == null) {
            log.warn("respDesc级联解析失败: API[{}], 模型[{}]不存在字段[{}], 级联路径:{}",
                    apiContext, curDefine.getModelCode(), lastKey, cascadePath);
            return null;
        }

        var param = new ModddelParam();
        param.setField(cascadePath);
        param.setType(parseParamType(FieldType.valueOf(targetField.getFieldType()), targetField.getRefModel()));
        param.setName(pathNameBuilder + "." + targetField.getName());
        param.setMemo(buildMemo(curDefine, targetField, "唯一主键"));
        param.setExampleValue(parseExampleValue(targetField));
        return param;
    }

    private static String buildMemo(IReadOnlyDefine define, IReadOnlyField field, String idMemo) {
        if(Tools.eq(field.getKey(), "id")) {
            return "【ID】" + idMemo;
        } else if(Tools.eq(field.getFieldType(), FieldType.One2Many, FieldType.Many2One, FieldType.One2One, FieldType.Many2Many, FieldType.ListField, FieldType.ObjectField)){
            return JSONObject.toJSONString(Map.of("modelCode", define.getModelCode(), "modelName",define.getModelName()));
        } else {
            return (Boolean.TRUE.equals(field.getNotEmpty()) ? "【非空】" : "")
                    + (Boolean.TRUE.equals(field.getUseDefault()) ? "【默认值:" + field.getDefaultValue() + "】" : "")
                    + (Tools.isEmpty(field.getMemo()) ? "" : field.getMemo())
                    + (field.getNeverUpdate() ? "【永不更新】" : "")
                    + (field.getSelections() == null ? "" : "所有枚举：" + field.getSelections());
        }
    }

    public static List<String> getAllFields(String desc) {
        LinkedHashSet<String> allFields = new LinkedHashSet<>();
        for (String part : desc.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;
            if (trimmed.contains(".")) {
                String[] segments = trimmed.split("\\.");
                StringBuilder pathBuilder = new StringBuilder();
                for (String seg : segments) {
                    if (!pathBuilder.isEmpty()) pathBuilder.append(".");
                    pathBuilder.append(seg);
                    allFields.add(pathBuilder.toString());
                }
            } else {
                allFields.add(trimmed);
            }
        }
        return new ArrayList<>(allFields);
    }

    public static Object buildExampleTypedValue(ModddelParam param) {
        String type = param.getType();
        String exampleValue = param.getExampleValue();
        if ("object".equals(type)) {
            return new HashMap<String, Object>();
        } else if ("array".equals(type)) {
            var list = new LinkedList<Map>();
            list.add(new HashMap());
            return list;
        } else if ("array<string>".equals(type)) {
            return List.of("1", "2", "3");
        } else if (type != null && type.startsWith("int")) {
            return Tools.toLong(exampleValue);
        } else if (type != null && type.startsWith("float")) {
            return Tools.toDouble(exampleValue);
        } else if ("boolean".equals(type)) {
            return false;
        } else if ("string".equals(type)) {
            return exampleValue != null ? exampleValue : "";
        }
        return exampleValue != null ? exampleValue : "";
    }
}
