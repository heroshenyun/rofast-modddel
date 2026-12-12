package com.rofast.boot.repository;

import com.rofast.boot.common.exceptions.*;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.core.memory.support.DoubleLevel;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.core.LocalModddel;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;


@Log4j2
@Component
@SuppressWarnings({"rawtypes", "unchecked"})
public class MemoryRepository {


    private static final Map<String, Map<String, LocalModddel>> memory1 = new ConcurrentHashMap<>();

    private static final Map<String, Map<String, Map<String, LocalModddel>>> memory2 = new ConcurrentHashMap<>();



    public List<String> insert(IReadOnlyDefine define, List<LocalModddel> models) throws CloneNotSupportedException {
        if (Tools.anyEmpty(define, models)) {
            throw new ParamDisallowedException("模型,操作数据必须都不为空");
        }

        for (var model : models) {
            if (model.getId() == null) {
                throw new ParamLackException("获取不到ID,无法修改内存模型");
            }
            if (model instanceof DoubleLevel<?> dm && dm.gainCategory() == null) {
                throw new ParamLackException("获取不到分类键值,无法修改内存模型");
            }
        }

        Map<String, LocalModddel> modelMap;
        if (define.getLevel() == 1) {
            modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
        } else if (define.getLevel() == 2) {
            var categoryCode = ((DoubleLevel) models.get(0)).gainCategory();
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }

        for (var model : models) {
            if (modelMap.containsKey(model.getId())) {
                throw new ResourceExistsException("资源已经存在,无法新增" + model.getId());
            }
        }
        return this.setMemoryValue(define, modelMap, models);


    }


    public List<String> update(IReadOnlyDefine define, List<LocalModddel> models) throws CloneNotSupportedException {
        if (Tools.anyEmpty(define, models)) {
            throw new ParamDisallowedException("模型,操作数据必须都不为空");
        }
        for (var model : models) {
            if (model.getId() == null) {
                throw new ParamLackException("获取不到ID,无法修改内存模型");
            }
            if (model instanceof DoubleLevel<?> dm && dm.gainCategory() == null) {
                throw new ParamLackException("获取不到分类键值,无法修改内存模型");
            }
        }

        Map<String, LocalModddel> modelMap;
        if (define.getLevel() == 1) {
            modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
        } else if (define.getLevel() == 2) {
            var categoryCode = ((DoubleLevel) models.get(0)).gainCategory();
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }

        for (var model : models) {
            if (!modelMap.containsKey(model.getId())) {
                throw new ResourceExistsException("资源不存在,无法修改" + model.getId());
            }
        }
        return this.setMemoryValue(define, modelMap, models);

    }


    public List<String> save(IReadOnlyDefine define, List<LocalModddel> models) throws CloneNotSupportedException {

        if (Tools.anyEmpty(define, models)) {
            throw new ParamDisallowedException("模型,操作数据必须都不为空");
        }
        if (define.getLevel() == 1) {
            models.forEach(m -> {
                if (m.getId() == null) {
                    throw new ParamLackException("获取不到ID,无法保存内存模型");
                }
            });
            var modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            return setMemoryValue(define, modelMap, models);
        }

        if (define.getLevel() == 2) {
            models.forEach(m -> {
                if (m.getId() == null) {
                    throw new ParamLackException("获取不到ID,无法修改内存模型");
                }
            });
            var categoryCode = ((DoubleLevel) models.get(0)).gainCategory();
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            var modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
            return setMemoryValue(define, modelMap, models);
        }

        throw new ParamDisallowedException("内存模型之支持最多两层存储");
    }

    private List<String> setMemoryValue(IReadOnlyDefine define, Map<String, LocalModddel> modelMap,
                                        List<LocalModddel> models) throws CloneNotSupportedException {
        var ids = new LinkedList<String>();
        for(LocalModddel param: models) {
            var id = param.getId();
            ids.add(id);
            var db = modelMap.get(id);
            //不存在对象，直接设置
            if (db == null) {
                modelMap.put(id, param.clone());
                continue;
            }
            //存在对象，挨个字段设置 TODO 检查，内存模型不允许使用关系型字段
            for (var field : define.getFieldMap().values()) {
                var pv = param.callGetter(field.getKey());
                if (pv == null || Modddel.ID.equals(field.getKey()) || field.getNeverUpdate()) {
                    continue;
                }
                if(FieldType.ListField.name().equals(field.getFieldType())) {
                    var newList = ((List<LocalModddel<?>>) pv).stream().map(i -> {
                        try {
                            return i.clone();
                        } catch (CloneNotSupportedException e) {
                            throw new RuntimeException(e);
                        }
                    }).toList();
                    db.callSetter(field, newList);
                } else if (FieldType.ObjectField.name().equals(field.getFieldType())) {
                    try {
                        db.callSetter(field, ((LocalModddel<?>) pv).clone());
                    } catch (CloneNotSupportedException e) {
                        throw new RuntimeException(e);
                    }
                } else {
                    db.callSetter(field, pv);
                }

            }
            if (param.get_setNull() != null) {
                for (var f : param.get_setNull()) {
                    var field = define.getFieldMap().get(f + "");
                    if (field != null && !Boolean.TRUE.equals(field.getNotEmpty())) {
                        db.callSetter(field, null);
                    }
                }
            }
        }
        return ids;
    }

    public void delete(IReadOnlyDefine define, List<String> ids, String... more) {
        if (Tools.anyEmpty(define, ids)) {
            throw new ParamDisallowedException("模型,ID数据必须都不为空");
        }
        if (define.getLevel() == 1) {
            var modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            for (var k : ids) {
                modelMap.remove(k);
            }
            return;
        }
        if (define.getLevel() == 2) {
            String categoryCode = (more != null && more.length > 0) ? more[0] : null;
            if (categoryCode == null) {
                throw new ParamDisallowedException("删除操作时,对于双层内存模型,分类键值不能为空");
            }
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            var modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
            for (var k : ids) {
                modelMap.remove(k);
            }
            return;
        }
        throw new ParamDisallowedException("内存模型之支持最多两层存储");
    }


    public List<LocalModddel> getByIds(IReadOnlyDefine define, List<String> ids, String... more) {
        if (Tools.anyEmpty(define, ids)) {
            throw new ParamDisallowedException("层级,模型code,ID数据必须都不为空");
        }
        List<LocalModddel> res = new ArrayList<>(ids.size());
        try {
            if (define.getLevel() == 1) {
                Map<String, LocalModddel> modelMap = memory1.computeIfAbsent(define.getModelCode(),
                        k -> new ConcurrentHashMap<>());
                for (var p : ids) {
                    var v = modelMap.get(p);
                    if (v != null) {
                        res.add(v.clone());
                    }
                }
            } else if (define.getLevel() == 2) {
                String categoryCode = (more != null && more.length > 0) ? more[0] : null;
                var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
                if (categoryCode == null) {
                    for (var modelMap : categoryMap.values()) {
                        for (var p : ids) {
                            var v = modelMap.get(p);
                            if (v != null) {
                                res.add(v.clone());
                            }
                        }
                    }
                } else {
                    var modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
                    for (var p : ids) {
                        var v = modelMap.get(p);
                        if (v != null) {
                            res.add(v.clone());
                        }
                    }
                    return res;
                }

            } else {
                throw new ParamDisallowedException("内存模型之支持最多两层存储");
            }
        } catch (CloneNotSupportedException e) {
            throw new CodingException("拷贝对象过程中,发现对象不支持克隆" + define.getModelCode());
        }
        return res;
    }


    public List<LocalModddel> selectList(IReadOnlyDefine define, LocalModddel param, PolishConfig config) {
        if (Tools.anyEmpty(define, param)) {
            throw new ParamDisallowedException("层级,模型code,查询条件都不能为空");
        }
        var from = config.getFrom();
        var size = config.getSize();
        List<LocalModddel> source = new ArrayList<>();
        if (define.getLevel() == 1) {
            var modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            source.addAll(modelMap.values());

        } else if (define.getLevel() == 2) {
            var categoryCode = ((DoubleLevel) param).gainCategory();
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            if (categoryCode == null) {
                for (var map : categoryMap.values()) {
                    source.addAll(map.values());
                }
            } else {
                var modelMap = categoryMap.computeIfAbsent(categoryCode, k -> new ConcurrentHashMap<>());
                source.addAll(modelMap.values());
            }
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }
        source.removeIf(v -> !v.filter(param));
        source.sort(LocalModddel::compareTo);

        List<LocalModddel> res = new ArrayList<>();
        int max = from + size;
        max = Math.min(max, source.size());
        try {
            for (int i = from; i < max; i++) {
                res.add(source.get(i).clone());
            }
        } catch (CloneNotSupportedException e) {
            throw new RuntimeException(e);
        }
        return res.stream().map(v -> {
            try {
                return v.clone();
            } catch (CloneNotSupportedException e) {
                throw new CodingException("拷贝对象过程中,发现对象不支持克隆" + define.getModelCode());
            }
        }).collect(Collectors.toList());


    }



    public List<LocalModddel> selectByPolish(IReadOnlyDefine define, PolishNotation polishInput, PolishConfig config) {
        if (Tools.anyEmpty(define)) {
            throw new ParamDisallowedException("模型对象不能为空");
        }
        var polish = polishInput == null ? new PolishNotation("") : polishInput;
        var from = config.getFrom();
        var size = config.getSize();

        List<LocalModddel> source = new ArrayList<>();
        if (define.getLevel() == 1) {
            var modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            source.addAll(modelMap.values());

        } else if (define.getLevel() == 2) {
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            Object categoryCode = polish.getField(define.getCategoryKey(), JudgeSymbol.EQ);
            if (categoryCode == null) {
                for (var map : categoryMap.values()) {
                    source.addAll(map.values());
                }
            } else {
                var modelMap = categoryMap.computeIfAbsent(categoryCode.toString(), k -> new ConcurrentHashMap<>());
                source.addAll(modelMap.values());
            }
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }


        source.removeIf(v -> !polish.test(v));
        source.sort(config::compare);

        List<LocalModddel> res = new ArrayList<>();
        int max = from + size;
        max = Math.min(max, source.size());
        for (int i = from; i < max; i++) {
            res.add(source.get(i));
        }
        return res.stream().map(v -> {
            try {
                return v.clone();
            } catch (CloneNotSupportedException e) {
                throw new CodingException("拷贝对象过程中,发现对象不支持克隆" + define.getModelCode());
            }
        }).collect(Collectors.toList());


    }

    public Long countByPolish(IReadOnlyDefine define, PolishNotation polish) {
        if (Tools.anyEmpty(define, polish)) {
            throw new ParamDisallowedException("层级,模型code,查询条件都不能为空");
        }
        List<LocalModddel> source = new ArrayList<>();
        if (define.getLevel() == 1) {
            var modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            source.addAll(modelMap.values());

        } else if (define.getLevel() == 2) {
            Object categoryCode = polish.getField(define.getCategoryKey(), JudgeSymbol.EQ);
            if (categoryCode == null) {
                log.warn("建议传入包含分‘(分类字段 eq 值)’的表达式,否则是全表扫描，影响效率,polish:{}， model：{}", polish,
                        define.getModelCode());
            }
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            if (categoryCode == null) {
                for (var map : categoryMap.values()) {
                    source.addAll(map.values());
                }
            } else {
                var modelMap = categoryMap.computeIfAbsent(categoryCode.toString(), k -> new ConcurrentHashMap<>());
                source.addAll(modelMap.values());
            }
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }
        source.removeIf(v -> !polish.test(v));
        return (long) source.size();
    }


    public <V> V viewField(IReadOnlyDefine define, String id, String field, Class<V> clazz, String category,
                           Supplier<LocalModddel> supplier) {
        Map<String, LocalModddel> modelMap = null;
        if (define.getLevel() == 1) {
            modelMap = memory1.get(define.getModelCode());
        } else if (category == null) {
            throw new BusinessException("双层模型必传分类字段");
        } else {
            var categoryMap = memory2.get(define.getModelCode());
            modelMap = categoryMap == null ? null : categoryMap.get(category);
        }
        var obj = modelMap == null ? null : modelMap.get(id);
        if (obj == null && supplier != null) {
            obj = supplier.get();
        }
        var value = obj == null ? null : obj.callGetter(field);
        return (V) value;
    }
    public Number increase(IReadOnlyDefine define,String id, String field, String category, Object value, Supplier<LocalModddel> supplier) {
        var fieldDef = define.getFieldMap().get(field);
        if(fieldDef == null || !Tools.eq(fieldDef.getFieldType(),
                FieldType.IntegerField, FieldType.LongField, FieldType.DoubleField, FieldType.CurrencyField)) {
            throw new CodingException("非数字类型，无法递增递减");
        }
        //尝试拿到值
        Map<String, LocalModddel> modelMap = null;
        if (define.getLevel() == 1) {
            modelMap = memory1.get(define.getModelCode());
        } else if (category == null) {
            throw new BusinessException("双层模型必传分类字段");
        } else {
            var categoryMap = memory2.get(define.getModelCode());
            modelMap = categoryMap == null ? null : categoryMap.get(category);
        }
        var obj = modelMap == null ? null : modelMap.get(id);
        if (obj == null && supplier != null) {
            obj = supplier.get();
        }
        if (obj == null) {
            throw new BusinessException("找不到对象，无法递增");
        }
        var fv = (Number) obj.callGetter(field);
        //尝试相加
        if(fieldDef.getFieldType().equals(FieldType.IntegerField.name())) {
            fv = (fv == null ? 0: (Integer)fv) + (value == null ? 1 : Tools.toInteger( value));

        } else if(fieldDef.getFieldType().equals(FieldType.LongField.name())) {
            fv = (fv == null ? 0L: (Long)fv) + (value == null ? 1L : Tools.toLong( value));

        }else if(fieldDef.getFieldType().equals(FieldType.DoubleField.name())) {
            fv = (fv == null ? 0L: (Double)fv) + (value == null ? 1.0 : Tools.toDouble( value));

        } else if(fieldDef.getFieldType().equals(FieldType.CurrencyField.name())) {
            fv = (fv == null ? BigDecimal.valueOf(0): (BigDecimal)fv).add( Tools.toBigDecimal(value, BigDecimal.valueOf(0)));

        } else {
            return fv;
        }
        //尝试设置值
        obj.callSetter(fieldDef, fv);
        return fv;
    }



    public List<String> exists(IReadOnlyDefine define, List<String> ids, String category) {
        if (Tools.anyEmpty(define, ids)) {
            throw new ParamDisallowedException("层级,模型code,查询条件都不能为空");
        }
        Map<String, LocalModddel> modelMap;
        if (define.getLevel() == 1) {
            modelMap = memory1.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());

        } else if (define.getLevel() == 2) {
            if (category == null) {
                throw new ParamDisallowedException("双层模型查询是否存在时候，必须传分类字段");
            }
            var categoryMap = memory2.computeIfAbsent(define.getModelCode(), k -> new ConcurrentHashMap<>());
            modelMap = categoryMap.computeIfAbsent(category, k -> new ConcurrentHashMap<>());
        } else {
            throw new ParamDisallowedException("内存模型之支持最多两层存储");
        }
        var exists = new LinkedList<String>();
        for (var id : ids) {
            if (modelMap.containsKey(id)) {
                exists.add(id);
            }
        }
        return exists;
    }
}
