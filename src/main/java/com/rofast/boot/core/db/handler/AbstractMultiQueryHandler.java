package com.rofast.boot.core.db.handler;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.*;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.tools.Tools;

import java.util.*;
import java.util.stream.Collectors;

public abstract class AbstractMultiQueryHandler {

    protected static final PolishNotation idInIds = new PolishNotation("( id in '${ids}')", false);

    protected final Modddel<?> dbModddel;

    protected AbstractMultiQueryHandler(Modddel<?> dbModddel) {
        this.dbModddel = dbModddel;
    }

    public abstract PolishNotation apply(PolishNotation polishNotation, IReadOnlyDefine define, String rootAlias);

    protected boolean isOwningSide(IReadOnlyField field) {
        if (Tools.eq(field.getFieldType(), FieldType.Many2One)) return true;
        if (FieldType.One2One.name().equals(field.getFieldType()) && Boolean.TRUE.equals(field.getOwning())) return true;
        if (FieldType.Many2Many.name().equals(field.getFieldType())) return true;
        return false;
    }

    public void loadIndirectFields(List<? extends Modddel> res, PolishFields fields, IReadOnlyDefine define) {
        for (var rfKey : fields.getIndirectFieldList()) {
            var fields2 = fields.getIndirectFields(rfKey);
            var field = define.getFieldMap().get(rfKey);
            var fieldType = field.getFieldType();
            if (!Tools.eq(fieldType, FieldType.Many2One, FieldType.One2Many, FieldType.One2One, FieldType.Many2Many)) {
                throw new ParamDisallowedException(
                        "DbModddel不支持的关系字段类型,field:" + rfKey + ", type:" + fieldType);
            }
            IReadOnlyDefine define2 = ModddelEnvironment.gainModel(field.getRefModel());
            if (define2 == null) {
                throw new ConfigException("关联模型找不到,model:" + field.getRefModel() + ",key:" + field.getRefKey());
            }
            fields2.resolve(define2);

            boolean isOwning = isOwningSide(field);
            boolean isList = Tools.eq(fieldType, FieldType.One2Many, FieldType.Many2Many);

            if (isOwning) {
                var refField = define.getFieldMap().get(field.getRefKey());

                if (FieldType.Many2Many.name().equals(fieldType)) {
                    Set<String> allIdSet = new HashSet<>();
                    for (var r : res) {
                        Object val = r.callGetter(refField);
                        if (val instanceof List<?> list) {
                            for (Object id : list) {
                                if (!Tools.isEmpty(id)) {
                                    allIdSet.add(id.toString());
                                }
                            }
                        }
                    }
                    if (allIdSet.isEmpty()) {
                        continue;
                    }
                    List<String> allIds = new ArrayList<>(allIdSet);
                    List<? extends Modddel> list2 = dbModddel.env(field.getRefModel())
                            .select(idInIds.build(Map.of("ids", allIds)), PolishConfig.all().fields(fields2));
                    Map<Object, Modddel> map2 = list2.stream()
                            .collect(Collectors.toMap(Modddel::getId, m -> m, (a, b) -> a));
                    for (var r : res) {
                        List<Modddel> listField = new ArrayList<>();
                        Object val = r.callGetter(refField);
                        if (val instanceof List<?> idList) {
                            for (Object id : idList) {
                                Modddel found = map2.get(id.toString());
                                if (found != null) {
                                    listField.add(found);
                                }
                            }
                        }
                        r.callSetter(field, listField);
                    }
                    continue;
                }

                var ids = res.stream().map(m -> m.callGetter(refField))
                        .filter(m -> !Tools.isEmpty(m)).distinct().toList();
                if (ids.isEmpty()) {
                    continue;
                }
                List<? extends Modddel> list2 = dbModddel.env(field.getRefModel()).select(idInIds.build(Map.of("ids", ids)), PolishConfig.all().fields(fields2));
                Map<Object, Modddel> map2 = list2.stream().collect(Collectors.toMap(Modddel::getId, m -> m));
                for (var r : res) {
                    r.callSetter(field, map2.get(r.callGetter(refField) + ""));
                }
            } else {
                var ids = res.stream().map(Modddel::getId).toList();
                if (ids.isEmpty()) {
                    continue;
                }
                var notation = new PolishNotation(new PolishExpression(field.getRefKey(), JudgeSymbol.IN, "ids",
                        ValueType.LIST_PLACEHOLDER_WITH_QUOTATION));
                if (!fields2.getDirectFieldList().contains(field.getRefKey())) {
                    fields2.addField(field.getRefKey());
                }
                List<? extends Modddel> list2 = dbModddel.env(field.getRefModel()).select(notation.build(Map.of("ids", ids)),
                        PolishConfig.of(0, isList ? 100 : ids.size()).fields(fields2));
                var refField = define2.getFieldMap().get(field.getRefKey());
                if (isList) {
                    for (var item1 : res) {
                        List<Modddel> listField = new ArrayList<>();
                        var id = item1.getId();
                        for (var item2 : list2) {
                            if (Tools.eq(id, item2.callGetter(refField))) {
                                listField.add(item2);
                            }
                        }
                        item1.callSetter(field, listField);
                    }
                } else {
                    Map<Object, Modddel> map2 = list2.stream().collect(Collectors.toMap(
                            m -> m.callGetter(refField) + "", m -> m, (a, b) -> a));
                    for (var r : res) {
                        r.callSetter(field, map2.get(r.getId()));
                    }
                }
            }
        }
    }

    public void checkOne2OneExclusivity(IReadOnlyDefine define, List<? extends Modddel> datas, boolean isInsert) {
        for (var field : define.getFieldMap().values()) {
            if (!FieldType.One2One.name().equals(field.getFieldType()) || !Boolean.TRUE.equals(field.getOwning())) {
                continue;
            }
            var refKeyValues = new java.util.LinkedHashMap<String, String>();
            var refField = define.getFieldMap().get(field.getRefKey());
            for (var data : datas) {
                var refKeyValue = data.callGetter(refField);
                if (refKeyValue == null || Tools.isEmpty(refKeyValue)) {
                    continue;
                }
                var key = refKeyValue.toString();
                if (refKeyValues.containsKey(key)) {
                    throw new ParamDisallowedException(
                            "One2One排他性冲突: 字段" + field.getKey() + "的refKey值[" + key + "]在本次提交中出现多次("
                                    + refKeyValues.get(key) + " 与 " + data.getId() + ")");
                }
                refKeyValues.put(key, data.getId());
            }
            if (refKeyValues.isEmpty()) {
                continue;
            }
            var ids = new ArrayList<>(refKeyValues.keySet());
            var notation = new PolishNotation(new PolishExpression(field.getRefKey(), JudgeSymbol.IN, ids,
                    ValueType.LIST_WITH_QUOTATION));
            var queryFields = Polish.ID_ONLY;
            queryFields.addField(field.getRefKey());
            var existing = dbModddel.select(notation,
                    PolishConfig.of(0, ids.size()).fields(queryFields));
            for (var exist : existing) {
                var refKeyValue = exist.callGetter(refField);
                if (refKeyValue == null) continue;
                var existId = exist.getId();
                if (isInsert) {
                    throw new ParamDisallowedException(
                            "One2One排他性冲突: 字段" + field.getKey() + "的值[" + refKeyValue + "]已被记录[" + existId + "]占用");
                } else {
                    var selfId = refKeyValues.get(refKeyValue.toString());
                    if (!existId.equals(selfId)) {
                        throw new ParamDisallowedException(
                                "One2One排他性冲突: 字段" + field.getKey() + "的值[" + refKeyValue + "]已被其他记录[" + existId + "]占用");
                    }
                }
            }
        }
    }
}
