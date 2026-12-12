package com.rofast.boot.modddels.env;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.common.anno.field.BooleanField;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.enums.MetricType;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.SelectionItem;
import com.rofast.boot.tools.InjectTools;
import lombok.*;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

@EqualsAndHashCode(callSuper = true)
@SuppressWarnings({"rawtypes","unused"})
@NoArgsConstructor
@Data
@ValueObject(name = "模型字段", code = "modddel-field")
public class ModddelField extends ValueObjectModddel<ModddelField> implements IReadOnlyField {

    public static final int TEXT = 4096;

    @StringField(name = "字段编码", notEmpty = true)
    private String key;

    @StringField(name = "字段名称", notEmpty = true)
    private String name;

    @StringField(name = "字段类型", selection = FieldType.class)
    private String fieldType;

    @BooleanField(name = "使用默认值")
    private Boolean useDefault;

    @Comment("默认值")
    private Object defaultValue;

    @StringField(name = "sql键值")
    private String sqlKey;

    @BooleanField(name = "是否不允许为空", notEmpty = true)
    private Boolean notEmpty;

    @Comment("关系字段用")
    @StringField(name = "字段外键/向量来源字段")
    private String refKey;

    @Comment("关系字段用")
    @StringField(name = "外部模型")
    private String refModel;

    @Comment("One2One关系字段用,表示外键是否存储在本表")
    @BooleanField(name = "是否持有外键")
    private Boolean owning;

    @BooleanField(name = "永不更新", notEmpty = true)
    private Boolean neverUpdate;

    @BooleanField(name = "是否唯一")
    private Boolean unique;

    @BooleanField(name = "是否建索引")
    private Boolean dbIndex;

    @IntegerField(name = "序号", notEmpty = true)
    private Integer index;

    @Comment("String时候代表数据库长度, Currency时候代表小数位数")
    @IntegerField(name = "长度/向量维度/小数几位")
    private Integer length;

    @BooleanField(name = "是否有枚举", notEmpty = true)
    private Boolean hasSelection;

    @StringField(name = "字典编码")
    private String dict;

    @Comment("向量字段用，距离度量类型：COSINE/IP/L2")
    @StringField(name = "距离度量", selection = MetricType.class)
    private String metricType;

    @StringField(name = "备注")
    private String memo;

    @JsonIgnore
    @Comment("缓存的getter Method")
    private transient Method getter;

    @JsonIgnore
    @Comment("缓存的setter Method")
    private transient Method setter;

    @Comment("枚举")
    private List<SelectionItem> selections;



    @Comment("字段类型")
    private Class clazz;


    public ModddelField(FieldType fieldType,String key, String name, Boolean notEmpty, int index, boolean neverUpdate, String memo ) {
        this.index = index;
        this.fieldType = fieldType.name();
        this.key = key;
        this.name = name;
        this.notEmpty = notEmpty;
        this.sqlKey = InjectTools.sqlField(key);
        this.neverUpdate = neverUpdate;
        this.memo = memo;
    }

    @JsonIgnore
    public Method getGetter() {
        return getter;
    }

    @JsonIgnore
    public Method getSetter() {
        return setter;
    }

    public void freeze() {
        if (this.selections != null) {
            this.selections = List.copyOf(this.selections);
        }
    }

    public void registerGetterSetter(Class<?> clazz) {
        try {
            this.getter = clazz.getMethod(InjectTools.fieldGetter(key));
        } catch (NoSuchMethodException e) {
            throw new RuntimeException("无法缓存getter Method: " + clazz.getName() + "." + this.key
                    + ", getterName=" + InjectTools.fieldGetter(key), e);
        }
        try {
            this.setter = clazz.getMethod(InjectTools.fieldSetter(key), this.clazz);
        } catch (NoSuchMethodException e) {
            String setterName = InjectTools.fieldSetter(key);
            Method fallback = null;
            for (Method m : clazz.getMethods()) {
                if (m.getName().equals(setterName) && m.getParameterCount() == 1) {
                    fallback = m;
                    break;
                }
            }
            if (fallback != null) {
                this.setter = fallback;
            } else {
                throw new RuntimeException("无法缓存setter Method: " + clazz.getName() + "." + this.key
                        + ", setterName=" + setterName
                        + ", expectedParamType=" + (this.clazz == null ? "null" : this.clazz.getName())
                        + ", 可用的同名方法: " + findMethodsByName(clazz, setterName), e);
            }
        }
    }

    private static List<String> findMethodsByName(Class<?> clazz, String name) {
        List<String> result = new ArrayList<>();
        for (Method m : clazz.getMethods()) {
            if (m.getName().equals(name)) {
                Class<?>[] paramTypes = m.getParameterTypes();
                String params = paramTypes.length == 0 ? "()" :
                        "(" + java.util.stream.Stream.of(paramTypes).map(Class::getName).collect(java.util.stream.Collectors.joining(", ")) + ")";
                result.add(m.getDeclaringClass().getSimpleName() + "." + name + params);
            }
        }
        return result;
    }
}
