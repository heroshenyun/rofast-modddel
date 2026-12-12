package com.rofast.boot.core.valueobject;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.common.exceptions.UnsupportedMethodException;
import com.rofast.boot.tools.Tools;

import java.util.*;

/**
 * 所有值对象模型的基类。
 * 值对象是不可变的，不包含业务逻辑。
 * 用于以易于理解和使用的形式表达数据。
 * 该类继承 MemoryModddel，提供基础的内存管理功能。
 *
 * @param <T> 继承 ValueObjectModddel 的模型类类型。
 */
@SuppressWarnings({"rawtypes", "unused"})
public class ValueObjectModddel<T extends ValueObjectModddel> extends LocalModddel<T> {


    public void checkAndSetDefault() {
        this.validCheck();
        this.setDefaultValue();
    }

    public void validCheck() {
        var data = this;
        var model = ModddelEnvironment.gainModel(this.gainModelCode());
        for (var field : model.getFieldMap().values()) {
            if (Boolean.TRUE.equals(field.getNotEmpty()) && Tools.isEmpty(data, field.getKey())) {
                throw new ParamDisallowedException(model.getModelCode() + "." + field.getKey() + "字段不能为空");
            }
        }
    }

    public void setDefaultValue() {
        var data = this;
        var model = ModddelEnvironment.gainModel(this.gainModelCode());
        for (var field : model.getFieldMap().values()) {
            var v = data.callGetter(field.getKey());
            if (v == null && Boolean.TRUE.equals(field.getUseDefault())) {
                data.callSetter(field, field.getDefaultValue());
            }
        }
    }

    /**
     * 值对象不支持单条数据操作。
     */
    @Override
    public String insert(T valueObjectModddel) {
        throw new UnsupportedMethodException("값对象不支持单条数据操作。");
    }

    /**
     * 值对象不支持 단일 데이터 조작.
     */
    @Override
    public String update(T valueObjectModddel) {
        throw new UnsupportedMethodException("值对象가 단일 데이터 조작을 지원하지 않습니다.");
    }

    /**
     * 值对象는 단일 데이터 조작을 지원하지 않습니다.
     */
    @Override
    public String save(T t) {
        throw new UnsupportedMethodException("值对象는 단일 데이터 조작을 지원하지 않습니다.");
    }

    /**
     * 值对象는 단일 데이터 조작을 지원하지 않습니다.
     */
    @Override
    public void delete(String id) {
        throw new UnsupportedMethodException("值对象는 단일 데이터 조작을 지원하지 않습니다.");
    }

    @Override
    public T selectById(String id, String field) {
        throw new UnsupportedMethodException("객체는 단일 쿼리를 지원하지 않습니다.");
    }

    @Override
    public T selectOne(PolishNotation polishNotation, PolishFields fields) {
        throw new UnsupportedMethodException("쿼리를 지원하지 않습니다.");
    }

    @Override
    public List<String> insert(List<T> params) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public List<String> update(List<T> params) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public List<String> save(List<T> params) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public void delete(List<String> ids) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public List<T> selectByIds(List<String> id, String fields) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public List<T> selectList(T param, PolishConfig config) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public List<T> select(PolishNotation polish, PolishConfig config) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }

    @Override
    public Long count(PolishNotation polishNotation) {
        throw new UnsupportedMethodException("지원하지 않습니다.");
    }


    @JsonIgnore
    @Override
    public  String getId() {
        return null;
    }

    @JsonIgnore
    @Override
    public void setId(String id) {
    }


}
