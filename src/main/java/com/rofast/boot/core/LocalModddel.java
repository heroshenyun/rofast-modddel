package com.rofast.boot.core;

import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.common.exceptions.BusinessException;

import java.lang.reflect.InvocationTargetException;
import java.util.*;

/**
 * 所有内存模型的基类。
 * 它提供了不同类型内存模型之间共享的通用功能和属性。
 *
 * @param <T> 继承此类的内存模型类型
 */
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class LocalModddel<T extends LocalModddel> extends Modddel<T> implements Comparable<T>, Cloneable {

    /**
     * 根据给定的波兰表示法从数据库中选择记录。
     *
     * @param polish 用于从数据库中选择记录的波兰表示法。
     * @return 匹配给定波兰表示法的记录列表。
     */
    public List<T> select(PolishNotation polish) {
        return this.select(polish, PolishConfig.of());
    }


    /**
     * 将指定对象的ID值与当前对象的ID值进行比较。
     *
     * @param o 待比较的对象。
     * @return 如果对象相等则返回 0；
     * 如果当前对象小于指定对象则返回负整数；
     * 如果当前对象大于指定对象则返回正整数。
     */
    @Override
    public int compareTo(T o) {
        return this.getId().compareTo(o.getId());
    }

    /**
     * 根据当前对象的字段对指定对象的字段进行过滤。
     *
     * @param param 待过滤的对象。
     * @return 如果指定对象的字段与当前对象的字段匹配则返回 true；否则返回 false。
     */
    public boolean filter(T param) {
        for (var field : gainModel().getDefaultFields()) {
            var fieldObj = gainModel().getFieldMap().get(field);
            var value2 = param.callGetter(fieldObj);
            if (value2 == null) {
                continue;
            }
            if (value2 instanceof Boolean ||
                    value2 instanceof Double ||
                    value2 instanceof Integer ||
                    value2 instanceof Long ||
                    value2 instanceof String) {
                var value1 = this.callGetter(fieldObj);
                if (!Tools.eq(value1, value2)) {
                    return false;
                }
            }

        }
        return true;
    }

    @Override
    public T clone() throws CloneNotSupportedException {
        var res = (T) super.clone();
        var modelCode = this.gainModelCode();
        var model = ModddelEnvironment.gainModel(modelCode);

        assert model != null;
        for (var field : model.getFieldMap().values()) {
            if (Tools.eq(field.getFieldType(), FieldType.ListField, FieldType.One2Many, FieldType.Many2Many)) {

                var value = callGetter(field);
                if (value == null) {
                    continue;
                }
                var list = (List<Modddel>) value;
                var newList = new ArrayList<>();
                for (var obj : list) {
                    var c = (LocalModddel) obj;
                    newList.add((c.clone()));
                }
                res.callSetter(field, newList);

            } else if (FieldType.ObjectField.name().equals(field.getFieldType())) {
                var value = (LocalModddel) callGetter(field);
                if (value == null) {
                    continue;
                }
                var newObj = value.clone();
                res.callSetter(field, newObj);

            } else if (Tools.eq(field.getFieldType(), FieldType.Many2One, FieldType.One2One)) {
                var value = (LocalModddel) callGetter(field);
                if (value == null) {
                    continue;
                }
                var newObj = value.clone();
                res.callSetter(field, newObj);
            }
        }
        return res;
    }

    @Override
    public Object call(String method, Object param) {
        var target = Arrays.stream(this.getClass().getMethods())
                .filter(m -> m.getName().equals(method)
                        && (param == null ? m.getParameterCount() == 0 :
                            m.getParameterCount() == 1 && m.getParameterTypes()[0].isAssignableFrom(param.getClass())))
                .findFirst()
                .orElse(null);
        if (target == null) {
            var paramType = param == null ? "null" : param.getClass().getSimpleName();
            var candidates = Arrays.stream(this.getClass().getMethods())
                    .filter(m -> m.getName().equals(method))
                    .map(m -> m.getParameterCount() == 0 ? "()" : m.getParameterTypes()[0].getSimpleName())
                    .toList();
            if (candidates.isEmpty()) {
                throw new BusinessException(gainModelCode() + " 中不存在方法: " + method);
            }
            throw new BusinessException(gainModelCode() + "." + method
                    + " 参数类型不匹配, 传入: " + paramType
                    + ", 可接受: " + candidates);
        }
        try {
            if (target.getParameterCount() == 0) {
                return target.invoke(this);
            }
            return target.invoke(this, param);
        } catch (InvocationTargetException e) {
            throw new BusinessException("方法执行失败[" + gainModelCode() + "." + method + "]: "
                    + e.getCause().getMessage());
        } catch (IllegalAccessException e) {
            throw new BusinessException("方法无法访问[" + gainModelCode() + "." + method + "]");
        }
    }
}
