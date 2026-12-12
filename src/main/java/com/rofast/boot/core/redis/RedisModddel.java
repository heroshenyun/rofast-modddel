package com.rofast.boot.core.redis;

import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;

import java.util.List;

/**
 * Redis 模型的基类。
 * 它继承 MemoryModddel 类，提供了 Redis 操作相关的功能。
 *
 * @param <T> 继承 RedisModddel 的模型类类型。
 */
@Getter
@Setter
@ToString
@Log4j2
@SuppressWarnings({"rawtypes","unused"})
public abstract class RedisModddel<T extends RedisModddel>  extends LocalModddel<T> {



    /**
     * 根据给定的字符串列表生成 Redis 键。
     *
     * @param params 用于生成 Redis 键的字符串列表。
     * @return 根据输入列表生成的当前模型的 Redis 键数组。
     */
    protected String[] redisKeys(List<String> params) {
        var modelCode = gainModelCode();
        var keys = new String[params.size()];
        for (int i = 0; i < params.size(); i++) {
            keys[i] = redisKey(modelCode, params.get(i));
        }
        return keys;
    }

    /**
     * 根据给定的字符串和模型编码生成 Redis 键。
     *
     * @param modelCode 给定的模型编码。
     * @param t         用于生成 Redis 键的字符串。
     * @return 根据输入字符串和模型编码生成的 Redis 键。
     */
    protected String redisKey(String modelCode, String t) {
        if (Boolean.TRUE.equals(gainModel().getTenantIsolated())) {
            var tntId = ThreadLocalTools.getTntId();
            if (tntId != null) {
                return modelCode + ":" + tntId + ":" + t;
            }
        }
        return modelCode + ":" + t;
    }

    /**
     * 获取当前模型的 Redis 过期时间。
     *
     * @return 当前模型的 Redis 过期时间（秒）。如果值为 0，表示键不会过期。
     */
    protected abstract long redisExpire();

    //=======================快捷方法是对基础方法的封装=======================

    /**
     * 向 Redis 数据库中插入单条记录。
     *
     * @param t 待插入的记录。
     * @return 已插入记录的 Redis 键。
     */
    @Override
    public String insert(T t) {
        return this.insert(List.of(t)).get(0);
    }

    /**
     * 更新 Redis 数据库中的单条记录。
     *
     * @param t 待更新的记录。
     * @return 已更新记录的 Redis 键。
     */
    @Override
    public String update(T t) {
        return this.update(List.of(t)).get(0);
    }

    /**
     * 保存单条记录到 Redis 数据库中。
     *
     * @param t 待保存的记录。
     * @return 已保存记录的 Redis 键。
     */
    @Override
    public String save(T t) {
        return this.save(List.of(t)).get(0);
    }

    /**
     * 根据ID从 Redis 数据库中删除单条记录。
     *
     * @param id 待删除记录的ID。
     */
    @Override
    public void delete(String id) {
        this.delete(List.of(id));
    }

    @Override
    public T selectById(String id, String fields) {
        var res = this.selectByIds(List.of(id), null);
        return res.isEmpty() ? null : res.get(0);
    }

    @Override
    public T selectOne(PolishNotation polishNotation, PolishFields fields) {
        var list = this.select(polishNotation, PolishConfig.of(0, 1).fields(fields));
        return Tools.isEmpty(list) ? null : list.get(0);
    }

    // ======================快捷方法区结束=======================


}
