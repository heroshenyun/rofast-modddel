package com.rofast.boot.core.redis;

import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.CodingException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.memory.support.DoubleLevel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.*;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.Lock;
import com.rofast.boot.tools.Tools;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;

import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * 以 Redis 列表结构管理数据的 Redis 模型基类。
 * 它提供了处理 Redis 中列表操作的方法。
 *
 * @param <T> 继承 RedisListModddel 的模型类类型。
 */
@Getter
@Setter
@ToString
@Log4j2
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class RedisListModddel<T extends RedisListModddel> extends RedisModddel<T>
        implements DoubleLevel<T> {

    //=======================分类即列表名 的相关操作====================
    /**
     * 该字段表示模型的分类值。
     */
    @JsonIgnore
    protected String __categoryValue;

    /**
     * 设置当前模型的分类值并返回当前模型。
     *
     * @param category 待设置的分类值。
     * @return 设置了分类值的当前模型。
     */
    @Override
    public T withCategory(String category) {
        this.__categoryValue = category;
        return (T) this;
    }

    /**
     * 获取当前模型的分类键。
     *
     * @return 当前模型的分类键。
     */
    @Override
    public String gainCategoryFieldKey() {
        var domain = this.getClass().getAnnotation(DomainEntity.class);
        if (domain == null) {
            throw new CodingException("传入的对象不是modddel模型实例");
        }
        if ("".equals(domain.categoryKey())) {
            throw new CodingException("您想要获取分类键,但是模型上没有设置");
        }
        return domain.categoryKey();
    }

    /**
     * 获取当前模型的分类值。
     *
     * @return 当前模型的分类值。
     */
    @Override
    public String gainCategory() {
        //  显式传入优先
        return this.__categoryValue != null ? this.__categoryValue :
                (String) this.callGetter(this.gainCategoryFieldKey());
    }

    /**
     * 从当前模型中获取分类值。
     * 如果当前模型实例中未设置分类值，将尝试从提供的数据对象中获取。
     *
     * @param data 从中提取分类值的数据对象。
     * @return 当前模型的分类值。
     */
    private String parseAndSetCategory(T data) {
        if (this.__categoryValue == null) {
            this.__categoryValue = data.gainCategory();
        }
        return this.__categoryValue;
    }


    // ==================数据操作区 四个基础方法实现=================

    /**
     * 以当前模型的分类值为键，向 Redis 数据库中插入多条记录。
     *
     * @param params 待插入的记录列表。
     * @return Redis 为插入记录生成的ID列表。
     */
    @Override
    public List<String> insert(List<T> params) {
        if (params == null || params.isEmpty()) {
            return List.of();
        }
        String category = parseAndSetCategory(params.get(0));
        for (var data : params) {
            if (!category.equals(data.gainCategory())) {
                throw new ParamDisallowedException(
                        "RedisListModddel批量新增的时候,分类值必须都是相同的:" + category + "," + data.gainCategory()
                );
            }
        }
        var redisKey = redisKeys(List.of(category))[0];
        var jsonArr = params.stream().map(JSONObject::toJSONString).map(i -> (Object) i).toList();
        gainRedisClient().lSetAll(redisKey, jsonArr, true);
        return params.stream().map(RedisListModddel::getId).toList();
    }

    /**
     * 更新 Redis 中的记录列表。
     *
     * @param params 待更新的记录列表。
     * @return Redis 为更新记录生成的ID列表。
     */
    @Override
    public List<String> update(List<T> params) {
        throw new CodingException("redis.list不推荐进行更新操作，因为难以找到原有对象，若有需要，请使用者自己实现");
    }

    /**
     * 保存记录列表到 Redis 中。
     *
     * @param params 待保存的记录列表。
     * @return Redis 为保存记录生成的ID列表。
     */
    @Override
    public List<String> save(List<T> params) {
        throw new CodingException("redis.list不推荐进行保存操作，因为无法判断重复，若有需要，请使用者自己实现");
    }

    /**
     * 根据ID从 Redis 中删除记录列表。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        throw new CodingException("redis.list不推荐删除操作，请使用pop弹出");
    }

    //=========================数据查询区域 四个基础方法======================


    /**
     * 根据ID从 Redis 中查询记录列表。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 匹配ID和字段的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        throw new CodingException("redis.list类型不支持按照ID拿值");
    }

    /**
     * 根据给定的波兰表示法和配置从 Redis 中查询记录列表。
     *
     * @param polish 需要传入 (categoryKey eq 'xxx') 形式的表达式。
     *               仅包含分类键值的表达式才生效
     * @param config 查询配置。仅 "from" 和 "size" 两个参数生效
     * @return 匹配给定波兰表示法和配置的记录列表。
     */
    @Override
    public List<T> select(PolishNotation polish, PolishConfig config) {
        var categoryValue = polish.getField(gainCategoryFieldKey(), JudgeSymbol.EQ);
        if (Tools.isEmpty(categoryValue)) {
            throw new BusinessException("为传入分类值，无法剪切list");
        }
        var modelCode = gainModelCode();
        var redisKey = redisKey(modelCode, categoryValue.toString());
        var redisData = gainRedisClient().lGet(redisKey, config.getFrom(), config.getFrom() + config.getSize());
        var clazz = getClass();
        var list = redisData == null ? null :
                redisData.stream().filter(Objects::nonNull)
                        .map(i -> (T)Convertor.toModddel(modelCode, i.toString()))
                        .toList();
        // 应用数据规则后置过滤（Redis 不支持波兰表示法下推）
        return list == null ? null : applyPostFilter(new java.util.ArrayList<>(list));
    }

    /**
     * 根据指定条件和配置查询记录列表。
     *
     * @param param  指定条件。必须包含分类值。
     * @param config 查询配置。
     * @return 匹配给定条件和配置的记录列表。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        if (param.gainCategory() == null) {
            throw new BusinessException("为传入分类值，无法剪切list");
        }
        return select(Polish.of("(" + gainCategoryFieldKey() + " eq '{" + param.gainCategory() + "}')"), config);
    }

    /**
     * 根据给定的波兰表示法查询记录总数。
     *
     * @param polishNotation 需要传入 (categoryKey eq 'xxx') 形式的表达式。
     *                       仅包含分类键值的表达式才生效
     * @return 匹配给定波兰表示法的记录总数。
     */
    @Override
    public Long count(PolishNotation polishNotation) {
        var categoryValue = polishNotation.getField(gainCategoryFieldKey(), JudgeSymbol.EQ);
        if (Tools.isEmpty(categoryValue)) {
            throw new BusinessException("为传入分类值，统计不了list长度");
        }
        return count(categoryValue.toString());
    }


    /**
     * 根据给定的分类值统计记录总数。
     *
     * @param categoryValue 待统计的指定分类值。
     * @return 匹配给定分类值的记录总数。
     */
    protected Long count(String categoryValue) {
        var redisKey = redisKey(gainModelCode(), categoryValue);
        return gainRedisClient().lGetListSize(redisKey);
    }


    /**
     * 根据给定的分类值和是否从右侧弹出，从列表中弹出一个元素。
     *
     * @param categoryValue 待弹出的指定分类值。
     * @param fromRight     是否从右侧弹出。
     * @return 弹出的元素，以 JSON 对象形式返回。
     */
    public T pop(String categoryValue, boolean fromRight) {
        var value = gainRedisClient().pop(redisKey(gainModelCode(), categoryValue), fromRight);
        return value == null ? null : Convertor.toModddel(gainModelCode(), value.toString());
    }

    /**
     * 从列表中弹出元素直到达到指定长度。
     *
     * @param length        列表应保持的指定长度。
     * @param categoryValue 待弹出的指定分类值。
     * @param fromRight     是否从右侧弹出。
     * @return 弹出的元素列表，以 JSON 对象形式返回。
     */
    public List<T> popToLength(Long length, String categoryValue, boolean fromRight) {
        synchronized (Lock.getLocalLock(categoryValue)) {
            var count = count(categoryValue);
            var list = new LinkedList<T>();
            var redisKey = redisKey(gainModelCode(), categoryValue);
            var clazz = this.getClass();
            for (int i = 0; i < count - length; i++) {
                var value = gainRedisClient().pop(redisKey, fromRight);
                if (value == null) {
                    break;
                }
                list.add(Convertor.toModddel(gainModelCode(), value.toString()));
            }
            return list;
        }
    }


}
