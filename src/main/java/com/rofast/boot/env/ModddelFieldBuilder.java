package com.rofast.boot.env;


import com.rofast.boot.common.anno.field.*;
import com.rofast.boot.common.enums.TimeDefault;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.core.db.TreeDbModddel;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.tools.InjectTools;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;

@SuppressWarnings({"rawtypes", "unchecked"})
public class ModddelFieldBuilder {

    public static ModddelField build(Field f, ModddelDefine model, int index,
                                     boolean neverUpdate, String fComment, Class clazz) {
        if (f.getDeclaredAnnotation(BooleanField.class) != null) {
            return buildBooleanField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(DoubleField.class) != null) {
            return buildDoubleField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(CurrencyField.class) != null) {
            return buildCurrencyField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(IntegerField.class) != null) {
            return buildIntegerField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(LongField.class) != null) {
            return buildLongField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(StringField.class) != null) {
            return buildStringField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(TimeField.class) != null) {
            return buildTimeField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(ListStrField.class) != null) {
            return buildListStrField(f, model, index, neverUpdate, fComment);
        }
        if (f.getDeclaredAnnotation(Many2One.class) != null) {
            return buildMany2OneField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(One2Many.class) != null) {
            return buildOne2ManyField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(One2One.class) != null) {
            return buildOne2OneField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(Many2Many.class) != null) {
            return buildMany2ManyField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(ListField.class) != null) {
            return buildListField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(ObjectField.class) != null) {
            return buildObjectField(f, model, index, neverUpdate, fComment, clazz);
        }
        if (f.getDeclaredAnnotation(VectorField.class) != null) {
            return buildVectorField(f, model, index, neverUpdate, fComment, clazz);
        }
        return null;
    }

    private static ModddelField buildBooleanField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(BooleanField.class);
        if (!f.getType().equals(Boolean.class)) {
            throw new ConfigException("@BooleanField只能修饰Boolean类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.BooleanField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || Boolean.TRUE.equals(anno.defaultValue()));
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(Boolean.class);
        return mf;
    }

    private static ModddelField buildDoubleField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(DoubleField.class);
        if (!f.getType().equals(Double.class)) {
            throw new ConfigException("@DoubleField只能修饰Double类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.DoubleField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || Math.abs(anno.defaultValue()) > 0.0000001);
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(Double.class);
        return mf;
    }

    private static ModddelField buildCurrencyField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(CurrencyField.class);
        if (!f.getType().equals(BigDecimal.class)) {
            throw new ConfigException("@CurrencyField只能修饰BigDecimal类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.CurrencyField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || anno.defaultValue().compareTo("0.0000001") > 0);
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(BigDecimal.class);
        mf.setLength(anno.decimal());
        return mf;
    }

    private static ModddelField buildIntegerField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(IntegerField.class);
        if (!f.getType().equals(Integer.class)) {
            throw new ConfigException("@IntegerField只能修饰Integer类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.IntegerField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || anno.defaultValue() != 0);
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(Integer.class);
        return mf;
    }

    private static ModddelField buildLongField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(LongField.class);
        if (!f.getType().equals(Long.class)) {
            throw new ConfigException("@LongField只能修饰Long类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.LongField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || anno.defaultValue() != 0L);
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(Long.class);
        return mf;
    }

    private static ModddelField buildStringField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(StringField.class);
        if (!f.getType().equals(String.class)) {
            throw new ConfigException("@StringField只能修饰String类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.StringField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || !Tools.isEmpty(anno.defaultValue()));
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(String.class);
        mf.setLength(anno.length());
        boolean hasSelection = !anno.selection().getName().equals("java.lang.Object");
        boolean hasDict = !Tools.isEmpty(anno.dict());
        if (hasSelection && hasDict) {
            throw new ConfigException("selection和dict不能同时配置,model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (hasSelection) {
            mf.setHasSelection(true);
            Selection sel = null;
            try {
                if (anno.selection().isEnum()) {
                    sel = (Selection) anno.selection().getEnumConstants()[0];
                } else {
                    sel = (Selection) anno.selection().getConstructor().newInstance();
                }
            } catch (Exception e) {
                throw new ConfigException("selection必须实现Selection接口，如果不是枚举，则需要无参构造方法,model:" + model.getModelCode() + ", field:" + mf.getKey());
            }
            mf.setSelections(sel.getSelections());
        }
        if (hasDict) {
            if(!"true".equalsIgnoreCase(SpringUtils.getProperty("modddels.dict.enabled"))) {
                throw new ConfigException("使用了dict字段但字典引擎未开启，请在配置中设置modddels.dict.enabled=true,model:" + model.getModelCode() + ", field:" + f.getName());
            }
            mf.setDict(anno.dict());
        }
        return mf;
    }

    private static ModddelField buildTimeField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(TimeField.class);
        if (!f.getType().equals(java.time.LocalDateTime.class)) {
            throw new ConfigException("@TimeField只能修饰LocalDateTime类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.TimeField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setClazz(java.time.LocalDateTime.class);
        mf.setUseDefault(anno.defaultValue() != TimeDefault.NONE);
        mf.setDefaultValue(anno.defaultValue().name());
        return mf;
    }

    private static ModddelField buildListStrField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment) {
        var anno = f.getDeclaredAnnotation(ListStrField.class);
        if (!f.getType().equals(List.class)) {
            throw new ConfigException("@ListString只能修饰List类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var fClazz = InjectTools.getListFieldClazz(f);
        if (fClazz == null || !fClazz.equals(String.class)) {
            throw new ConfigException("@ListString只能修饰List<String>类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.ListStrField, f.getName(), anno.name(), anno.notEmpty(), i, neverUpdate, fComment);
        mf.setUseDefault(anno.useDefault() || !Tools.isEmpty(anno.defaultValue()));
        mf.setDefaultValue(anno.defaultValue());
        mf.setClazz(List.class);
        mf.setLength(anno.length());
        boolean hasSelection = !anno.selection().getName().equals("java.lang.Object");
        boolean hasDict = !Tools.isEmpty(anno.dict());
        if (hasSelection && hasDict) {
            throw new ConfigException("selection和dict不能同时配置,model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (hasSelection) {
            mf.setHasSelection(true);
            Selection sel = null;
            try {
                if (anno.selection().isEnum()) {
                    sel = (Selection) anno.selection().getEnumConstants()[0];
                } else {
                    sel = (Selection) anno.selection().getConstructor().newInstance();
                }
            } catch (Exception e) {
                throw new ConfigException("selection必须实现Selection接口，如果不是枚举，则需要无参构造方法,model:" + model.getModelCode() + ", field:" + mf.getKey());
            }
            mf.setSelections(sel.getSelections());
        }
        if (hasDict) {
            if(!"true".equalsIgnoreCase(SpringUtils.getProperty("modddels.dict.enabled"))) {
                throw new ConfigException("使用了dict字段但字典引擎未开启，请在配置中设置modddels.dict.enabled=true,model:" + model.getModelCode() + ", field:" + f.getName());
            }
            mf.setDict(anno.dict());
        }
        return mf;
    }

    private static ModddelField buildMany2OneField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        var anno = f.getDeclaredAnnotation(Many2One.class);
        if (!InjectTools.hasExtend(clazz, DbModddel.class)) {
            throw new ConfigException("内存模型不能使用@Many2One关系字段,内存模型请使用@ListField或@ObjectField!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (f.getType().equals(List.class)) {
            throw new ConfigException("@Many2One不能修饰List类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.Many2One, f.getName(), anno.name(), null, i, true, fComment);
        if (clazz.getSuperclass().equals(TreeDbModddel.class) && "parent".equals(f.getName())) {
            mf.setRefModel(model.getModelCode());
            mf.setClazz(clazz);
        } else {
            mf.setRefModel(ModddelEnvironment.getModelCode(f.getType()));
            mf.setClazz(f.getType());
        }
        mf.setRefKey(anno.refKey());
        return mf;
    }

    private static ModddelField buildOne2ManyField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        var anno = f.getDeclaredAnnotation(One2Many.class);
        if (!InjectTools.hasExtend(clazz, DbModddel.class)) {
            throw new ConfigException("内存模型不能使用@One2Many关系字段,内存模型请使用@ListField!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (!f.getType().equals(List.class)) {
            throw new ConfigException("@One2Many只能修饰List类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.One2Many, f.getName(), anno.name(), null, i, true, fComment);
        if (clazz.getSuperclass().equals(TreeDbModddel.class) && "children".equals(f.getName())) {
            mf.setRefModel(model.getModelCode());
            mf.setClazz(clazz);
        } else {
            var fClazz = InjectTools.getListFieldClazz(f);
            if (fClazz == null) {
                throw new BusinessException(ModddelError.NOT_FOUND, "无法解析子元素类型");
            }
            mf.setRefModel(ModddelEnvironment.getModelCode(fClazz));
            mf.setClazz(List.class);
        }
        mf.setRefKey(anno.refKey());
        return mf;
    }

    private static ModddelField buildOne2OneField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        var anno = f.getDeclaredAnnotation(One2One.class);
        if (!InjectTools.hasExtend(clazz, DbModddel.class)) {
            throw new ConfigException("内存模型不能使用@One2One关系字段,内存模型请使用@ObjectField!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (f.getType().equals(List.class)) {
            throw new ConfigException("@One2One不能修饰List类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var mf = new ModddelField(FieldType.One2One, f.getName(), anno.name(), null, i, true, fComment);
        mf.setRefModel(ModddelEnvironment.getModelCode(f.getType()));
        mf.setClazz(f.getType());
        mf.setRefKey(anno.refKey());
        mf.setOwning(anno.owning());
        return mf;
    }

    private static ModddelField buildMany2ManyField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        var anno = f.getDeclaredAnnotation(Many2Many.class);
        if (!InjectTools.hasExtend(clazz, DbModddel.class)) {
            throw new ConfigException("内存模型不能使用@Many2Many关系字段,内存模型请使用@ListField!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        if (!f.getType().equals(List.class)) {
            throw new ConfigException("@Many2Many只能修饰List类型的字段!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var fClazz = InjectTools.getListFieldClazz(f);
        if (fClazz == null) {
            throw new BusinessException(ModddelError.NOT_FOUND, "无法解析子元素类型");
        }
        var mf = new ModddelField(FieldType.Many2Many, f.getName(), anno.name(), null, i, true, fComment);
        mf.setRefModel(ModddelEnvironment.getModelCode(fClazz));
        mf.setClazz(List.class);
        mf.setRefKey(anno.refKey());
        mf.setOwning(true);
        var localRef = model.getFieldMap().get(anno.refKey());
        if (localRef == null) {
            throw new ConfigException("@Many2Many配置错误: refKey(" + anno.refKey()
                    + ")在本模型不存在, field:" + f.getName() + ", model:" + model.getModelCode());
        }
        if (!FieldType.ListStrField.name().equals(localRef.getFieldType())) {
            throw new ConfigException("@Many2Many配置错误: refKey必须是ListStrField类型, 当前为:"
                    + localRef.getFieldType() + ", field:" + f.getName() + ", model:" + model.getModelCode());
        }
        return mf;
    }

    private static ModddelField buildListField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        boolean has = InjectTools.hasExtend(clazz, DbModddel.class);
        if (has) {
            throw new ConfigException("数据库模型不能配置@ListField类型字段,请使用@One2Many!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var anno = f.getDeclaredAnnotation(ListField.class);
        ModddelField mf = new ModddelField(FieldType.ListField, f.getName(), anno.name(), anno.notEmpty(), i, true, fComment);
        var fClazz = InjectTools.getListFieldClazz(f);
        if (fClazz == null) {
            throw new ConfigException("@ListField无法解析泛型子元素类型,model:" + model.getModelCode() + ", field:" + f.getName());
        }
        mf.setRefModel(ModddelEnvironment.getModelCode(fClazz));
        mf.setClazz(List.class);
        return mf;
    }

    private static ModddelField buildObjectField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        boolean has = InjectTools.hasExtend(clazz, DbModddel.class);
        if (has) {
            throw new ConfigException("数据库模型不能配置@ObjectField类型字段,请使用@Many2One或@One2One!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var anno = f.getDeclaredAnnotation(ObjectField.class);
        ModddelField mf = new ModddelField(FieldType.ObjectField, f.getName(), anno.name(), anno.notEmpty(), i, true, fComment);
        mf.setRefModel(ModddelEnvironment.getModelCode(f.getType()));
        mf.setClazz(f.getType());
        return mf;
    }

    private static ModddelField buildVectorField(Field f, ModddelDefine model, int i, boolean neverUpdate, String fComment, Class clazz) {
        if (!InjectTools.hasExtend(clazz, DbModddel.class)) {
            throw new ConfigException("@VectorField仅限DbModddel的子类使用!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        var anno = f.getDeclaredAnnotation(VectorField.class);
        if (!f.getType().equals(String.class)) {
            throw new ConfigException("@VectorField只能修饰String类型的字段(JSON数组格式)!model:" + model.getModelCode() + ", field:" + f.getName());
        }
        ModddelField mf = new ModddelField(FieldType.VectorField, f.getName(), anno.name(), true, i, neverUpdate, fComment);
        int dimension = anno.dimension();
        if (dimension == -1) {
            String dimStr = SpringUtils.getProperty("modddels.embed.dimension");
            if (Tools.isEmpty(dimStr)) {
                throw new ConfigException("向量字段[" + model.getModelCode() + "." + f.getName()
                        + "]未指定dimension，且全局配置modddels.embed.dimension缺失");
            }
            dimension = Integer.parseInt(dimStr.trim());
        }
        mf.setLength(dimension);
        mf.setMetricType(anno.metricType().name());
        if (!Tools.isEmpty(anno.refKey())) {
            mf.setRefKey(anno.refKey());
        }
        mf.setClazz(f.getType());
        return mf;
    }
}
