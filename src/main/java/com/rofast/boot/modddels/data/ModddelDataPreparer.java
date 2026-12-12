package com.rofast.boot.modddels.data;

import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.enums.TimeDefault;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.modddels.data.interfaze.IdDbSegmentGenerator;
import com.rofast.boot.modddels.data.interfaze.IdGenerator;
import com.rofast.boot.modddels.data.interfaze.IdRedisIncrGenerator;
import com.rofast.boot.modddels.data.interfaze.IdSnowflakeGenerator;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@ValueObject(name = "数据准备器", code = "modddel-data-preparer")
@SuppressWarnings({"rawtypes", "unchecked"})
public class ModddelDataPreparer extends ValueObjectModddel<ModddelDataPreparer> {

    public List<String> checkOrGenId(IReadOnlyDefine define, List<? extends Modddel> datas) {
        String modelCode = define.getModelCode();
        boolean isExternal = Tools.eq(define.getIdFrom(), IdSource.EXTERNAL);
        boolean isInitData = "true".equals(ThreadLocalTools.get(ThreadLocalTools.MODDDEL_INIT_DATA));

        for (var data : datas) {
            boolean hasId = !Tools.isEmpty(data.getId());
            if (isExternal) {
                if (!hasId) {
                    throw new ParamDisallowedException(modelCode + ".ID为依赖外部输入,所以新增的时候不应该为空");
                }
            } else {
                if (hasId && !isInitData) {
                    throw new ParamDisallowedException(modelCode + ".ID由系统自动生成,不允许外部传入");
                }
            }
        }

        if (isExternal) {
            Set<String> seen = new HashSet<>();
            List<String> duplicateIds = new LinkedList<>();
            for (var data : datas) {
                if (!seen.add(data.getId())) {
                    duplicateIds.add(data.getId());
                }
            }
            if (!duplicateIds.isEmpty()) {
                throw new ParamDisallowedException(modelCode + "参数中ID存在重复：" + duplicateIds);
            }
            for (var data : datas) {
                data.setId(data.getId().trim());
            }
            return datas.stream().map(Modddel::getId).collect(Collectors.toList());
        }
        if (isInitData ) {
            return datas.stream().map(Modddel::getId).collect(Collectors.toList());
        }
        //设置id
        IdGenerator generator = switch (IdSource.valueOf(define.getIdFrom())) {
            case REDIS_INCR -> this.envImpl(IdRedisIncrGenerator.class);
            case SNOWFLAKE -> this.envImpl(IdSnowflakeGenerator.class);
            case DB_SEGMENT -> this.envImpl(IdDbSegmentGenerator.class);
            default -> throw new ParamDisallowedException(modelCode + "或者没有传入ID，或者ID策略不支持" + JSONObject.toJSONString(datas.get(0)) + "， 策略" + define.getIdFrom());
        };
        for (var data : datas) {
            data.setId(generator.nextId(modelCode));
        }
        return datas.stream().map(Modddel::getId).collect(Collectors.toList());
    }

    public void checkIdAndTrim(IReadOnlyDefine define, List<? extends Modddel> datas) {
        String modelCode = define.getModelCode();
        for (var data : datas) {
            if (Tools.isEmpty(data.getId())) {
                throw new ParamDisallowedException(modelCode + "更新时ID不能为空");
            } else {
                data.setId(data.getId().trim());
            }
        }
    }

    public void validCheckForInsert(IReadOnlyDefine define, List<? extends Modddel> datas) {
        var fields = define.getFieldMap().values();
        for (var data : datas) {
            for (var field : fields) {
                var v = data.callGetter(field.getKey());
                if (Boolean.TRUE.equals(field.getNotEmpty()) && Tools.isEmpty(data, field.getKey())) {
                    throw new ParamDisallowedException(define.getModelName() + "的【" + field.getName() + "】(" + define.getModelCode() + "." + field.getKey() + "字段)不能为空");
                }
                if (FieldType.StringField.name().equals(field.getFieldType()) && v != null && v.toString().length() > field.getLength()) {
                    throw new ParamDisallowedException(define.getModelCode() + "." + field.getKey() + "字段长度不能超过" + field.getLength() + ",v:" + v);
                }
                if (FieldType.ListStrField.name().equals(field.getFieldType()) && v instanceof List<?> list) {
                    int totalLen = String.join(",", (List<String>) list).length();
                    if (totalLen > field.getLength()) {
                        throw new ParamDisallowedException(define.getModelCode() + "." + field.getKey() + "字段序列化后长度不能超过" + field.getLength());
                    }
                }
            }
            checkAndTrimForeignKeyFields(define, data);
        }
    }

    public void validCheckForUpdate(IReadOnlyDefine define, List<? extends Modddel> datas) {
        var fields = define.getFieldMap().values();
        for (var data : datas) {
            Set<String> setNullFields = Tools.isEmpty(data.get_setNull()) ? Collections.emptySet() : new HashSet<>(data.get_setNull());
            for (var field : fields) {
                if (Boolean.TRUE.equals(field.getNotEmpty()) && setNullFields.contains(field.getKey())) {
                    throw new ParamDisallowedException(define.getModelName() + "的【" + field.getName() + "】(" + define.getModelCode() + "." + field.getKey() + "字段)标记为非空,不能通过setNull置空");
                }
                var v = data.callGetter(field.getKey());
                if (FieldType.StringField.name().equals(field.getFieldType()) && v != null && v.toString().length() > field.getLength()) {
                    throw new ParamDisallowedException(define.getModelCode() + "." + field.getKey() + "字段长度不能超过" + field.getLength() + ",v:" + v);
                }
                if (FieldType.ListStrField.name().equals(field.getFieldType()) && v instanceof List<?> list) {
                    int totalLen = String.join(",", (List<String>) list).length();
                    if (totalLen > field.getLength()) {
                        throw new ParamDisallowedException(define.getModelCode() + "." + field.getKey() + "字段序列化后长度不能超过" + field.getLength());
                    }
                }
            }
            checkAndTrimForeignKeyFields(define, data);
        }
    }

    private void checkAndTrimForeignKeyFields(IReadOnlyDefine define, Modddel data) {
        for (var field : define.getFieldMap().values()) {
            boolean isMany2One = FieldType.Many2One.name().equals(field.getFieldType());
            boolean isOne2OneOwning = FieldType.One2One.name().equals(field.getFieldType()) && Boolean.TRUE.equals(field.getOwning());
            if (isMany2One || isOne2OneOwning) {
                var fkValue = data.callGetter(field.getRefKey());
                if (fkValue instanceof String fkStr) {
                    String trimmed = fkStr.trim();
                    if (trimmed.isEmpty()) {
                        throw new ParamDisallowedException(define.getModelCode() + "." + field.getRefKey() + "外键字段不能为空字符串");
                    }
                    if (!fkStr.equals(trimmed)) {
                        data.callSetter(define.getFieldMap().get(field.getRefKey()), trimmed);
                    }
                }
            }
        }
    }

    public void setDefaultValueForInsert(IReadOnlyDefine define, List<? extends Modddel> datas) {
        doSetDefaults(define, datas);
    }

    public void setDefaultValueForUpdate(IReadOnlyDefine define, List<? extends Modddel> datas) {
        handleSetNull(define, datas);
    }

    private void doSetDefaults(IReadOnlyDefine define, List<? extends Modddel> datas) {
        var fields = define.getFieldMap().values();
        for (var data : datas) {
            for (var field : fields) {
                var v = data.callGetter(field.getKey());
                if (v == null && Boolean.TRUE.equals(field.getUseDefault())) {
                    if (!FieldType.TimeField.name().equals(field.getFieldType())) {
                        data.callSetter(field, field.getDefaultValue());
                    } else {
                        var time = resolveTimeDefault(field.getDefaultValue().toString());
                        data.callSetter(field, time);
                    }
                }
            }
        }
    }

    private void handleSetNull(IReadOnlyDefine define, List<? extends  Modddel> datas) {
        for (var data : datas) {
            if (Tools.isEmpty(data.get_setNull())) {
                continue;
            }
            for (var nullField : data.get_setNull()) {
                var field = define.getFieldMap().get((String) nullField);
                if (field != null && !Boolean.TRUE.equals(field.getNotEmpty())
                        && Boolean.TRUE.equals(field.getUseDefault())) {
                    if (!FieldType.TimeField.name().equals(field.getFieldType())) {
                        data.callSetter(field, field.getDefaultValue());
                    } else {
                        var time = resolveTimeDefault(field.getDefaultValue().toString());
                        if (time != null) {
                            data.callSetter(field, time);
                        }
                    }
                }
            }
            if(data.get_setNull() == null) {
                return;
            }
            data.get_setNull().removeIf(f -> {
                var field = define.getFieldMap().get((String) f);
                return field != null && (Boolean.TRUE.equals(field.getNotEmpty()) || data.callGetter(field.getKey()) != null);
            });
        }
    }

    private LocalDateTime resolveTimeDefault(String defaultValue) {
        return switch (TimeDefault.valueOf(defaultValue)) {
            case NOW -> LocalDateTime.now();
            case TODAY -> LocalDate.now().atStartOfDay();
            case CUR_MONTH -> LocalDate.now().withDayOfMonth(1).atStartOfDay();
            case CUR_YEAR -> LocalDate.now().withDayOfYear(1).atStartOfDay();
            case NONE -> throw new ParamDisallowedException("时间字段默认值策略不能为NONE");
        };
    }
}
