package com.rofast.boot.env;


import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.tools.Tools;

import java.util.HashMap;
import java.util.Map;

public class ModddelSelfChecker {

    public static void selfCheck(Map<String, ModddelDefine> modelMap) {
        for (var define : modelMap.values()) {
            for (var field : define.getFieldMap().values()) {
                checkRelationField(define, field, modelMap);
                checkEmbedField(define, field, modelMap);
            }
        }
        checkIdPrefixConflict(modelMap);
    }

    private static void checkRelationField(ModddelDefine define, ModddelField field, Map<String, ModddelDefine> modelMap) {
        if (FieldType.Many2One.name().equals(field.getFieldType())) {
            var refKey = define.getFieldMap().get(field.getRefKey());
            if (refKey == null) {
                throw new ConfigException(
                        "在本模型上找不到您配置的外键:refKey:" + field.getRefKey() + ",当前字段:" +
                                field.getKey() + ", 当前模型 model:" + define.getModelCode()
                );
            }
        }
        if (FieldType.One2Many.name().equals(field.getFieldType())) {
            var outModel = modelMap.get(field.getRefModel());
            if (outModel == null) {
                throw new ConfigException("按照您的配置,找不到当前字段(" + field.getKey() + ")的外部模型,outModel"
                        + field.getRefModel() + ",modelCode:" + define.getModelCode()
                );
            }
            var refKey = outModel.getFieldMap().get(field.getRefKey());
            if (refKey == null) {
                throw new ConfigException("在外部模型(" + field.getRefModel() + ")中找不到您配置的外键:refKey:"
                        + field.getRefKey() + ",当前字段:" + field.getKey() + " 当前model:" +
                        define.getModelCode()
                );
            }
        }
        if (FieldType.One2One.name().equals(field.getFieldType())) {
            checkOne2OneField(define, field, modelMap);
        }
        if (FieldType.Many2Many.name().equals(field.getFieldType())) {
            checkMany2ManyField(define, field, modelMap);
        }
    }

    private static void checkOne2OneField(ModddelDefine define, ModddelField field, Map<String, ModddelDefine> modelMap) {
        var outModel = modelMap.get(field.getRefModel());
        if (outModel == null) {
            throw new ConfigException("One2One配置错误: 找不到外部模型(" + field.getRefModel()
                    + "),当前字段:" + field.getKey() + ",当前模型:" + define.getModelCode());
        }
        if (Boolean.TRUE.equals(field.getOwning())) {
            var refKey = define.getFieldMap().get(field.getRefKey());
            if (refKey == null) {
                throw new ConfigException("One2One配置错误: owning=true但refKey(" + field.getRefKey()
                        + ")在本模型上不存在,当前字段:" + field.getKey() + ",当前模型:" + define.getModelCode());
            }
        } else {
            var refKey = outModel.getFieldMap().get(field.getRefKey());
            if (refKey == null) {
                throw new ConfigException("One2One配置错误: owning=false但refKey(" + field.getRefKey()
                        + ")在对方模型(" + field.getRefModel() + ")上不存在,当前字段:" + field.getKey()
                        + ",当前模型:" + define.getModelCode());
            }
        }
        var counterField = findCounterOne2OneField(define, field, modelMap);
        if (counterField != null) {
            if (field.getOwning().equals(counterField.getOwning())) {
                throw new ConfigException("One2One配置冲突: 双方owning配置相同(均为" + field.getOwning()
                        + "),必须一真一假。字段:" + field.getKey() + "(" + define.getModelCode()
                        + ") 与 字段:" + counterField.getKey() + "(" + field.getRefModel() + ")");
            }
        } else {
            if (!Boolean.TRUE.equals(field.getOwning())) {
                throw new ConfigException("One2One配置错误: 单方声明时owning必须为true。字段:"
                        + field.getKey() + ",当前模型:" + define.getModelCode()
                        + ",对方模型:" + field.getRefModel() + "上未找到对应的One2One声明");
            }
        }
    }

    private static ModddelField findCounterOne2OneField(ModddelDefine define, ModddelField field, Map<String, ModddelDefine> modelMap) {
        var outModel = modelMap.get(field.getRefModel());
        if (outModel == null) {
            return null;
        }
        for (var f : outModel.getFieldMap().values()) {
            if (FieldType.One2One.name().equals(f.getFieldType())
                    && define.getModelCode().equals(f.getRefModel())
                    && field.getRefKey().equals(f.getRefKey())) {
                return f;
            }
        }
        return null;
    }

    private static void checkMany2ManyField(ModddelDefine define, ModddelField field, Map<String, ModddelDefine> modelMap) {
        var outModel = modelMap.get(field.getRefModel());
        if (outModel == null) {
            throw new ConfigException("Many2Many配置错误: 找不到refModel(" + field.getRefModel()
                    + "), 当前字段:" + field.getKey() + ", 当前模型:" + define.getModelCode());
        }
        var localRef = define.getFieldMap().get(field.getRefKey());
        if (localRef == null) {
            throw new ConfigException("Many2Many配置错误: refKey(" + field.getRefKey()
                    + ")在本模型不存在, 当前字段:" + field.getKey() + ", 当前模型:" + define.getModelCode());
        }
        if (!FieldType.ListStrField.name().equals(localRef.getFieldType())) {
            throw new ConfigException("Many2Many配置错误: refKey必须是ListStrField类型, 当前为:"
                    + localRef.getFieldType() + ", 当前字段:" + field.getKey() + ", 当前模型:" + define.getModelCode());
        }
    }

    private static void checkEmbedField(ModddelDefine define, ModddelField field, Map<String, ModddelDefine> modelMap) {
        if (Tools.eq(field.getFieldType(), FieldType.ListField, FieldType.ObjectField)) {
            var refModel = modelMap.get(field.getRefModel());
            if (refModel == null) {
                throw new ConfigException(
                        field.getFieldType() + "配置错误: 找不到refModel(" + field.getRefModel()
                                + "),当前字段:" + field.getKey() + ",当前模型:" + define.getModelCode()
                );
            }
//            if (!ModddelType.VALUE_OBJECT.name().equals(refModel.getType())) {
//                throw new ConfigException(
//                        field.getFieldType() + "[" + field.getKey() + "]的refModel(" + field.getRefModel()
//                                + ")必须是@ValueObject类型,当前refModel类型为:" + refModel.getType()
//                                + ",当前模型:" + define.getModelCode()
//                );
//            }
        }
    }

    private static void checkIdPrefixConflict(Map<String, ModddelDefine> modelMap) {
        Map<String, String> prefixOwner = new HashMap<>();
        for (var define : modelMap.values()) {
            if (IdSource.EXTERNAL.name().equals(define.getIdFrom())
                    || IdSource.SNOWFLAKE.name().equals(define.getIdFrom())) {
                continue;
            }
            String effectivePrefix = Tools.isEmpty(define.getIdPrefix())
                    ? define.getModelCode() : define.getIdPrefix();
            var existing = prefixOwner.put(effectivePrefix, define.getModelCode());
            if (existing != null) {
                throw new ConfigException(
                        "ID前缀冲突: 模型[" + define.getModelCode() + "]与模型[" + existing
                                + "]使用了相同的前缀[" + effectivePrefix + "]，请通过@Id.prefix指定不同前缀"
                );
            }
        }
    }
}
