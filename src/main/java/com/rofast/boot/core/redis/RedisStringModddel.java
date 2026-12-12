package com.rofast.boot.core.redis;

import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.CodingException;
import com.rofast.boot.modddels.data.ModddelDataColumnRule;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.Tools;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * 以 Redis 字符串结构管理数据的 Redis 模型基类，
 * 提供基本的增删改查操作和其他功能。
 * 它继承 {@link RedisModddel} 类，实现了管理 Redis 字符串数据的通用方法。
 *
 * @param <T> 继承 RedisStringModddel 的模型类类型。
 */
@Getter
@Setter
@ToString
@Log4j2
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class RedisStringModddel<T extends RedisStringModddel> extends RedisModddel<T> {

    // ==================数据操作区 四个基础方法实现=================

    /**
     * 向 Redis 中插入多条记录。记录以 JSON 格式插入到 Redis 中。
     *
     * @param params 待插入的记录列表。
     * @return 插入后的ID列表。
     */
    @Override
    public List<String> insert(List<T> params) {
        return this.save(params);
    }

    /**
     * 更新 Redis 中的多条记录。
     * 先从 Redis 获取已有完整对象，剔除禁用字段后，合并用户传入的变更，再存入 Redis。
     *
     * @param params 待更新的记录列表。
     * @return 更新后的ID列表。
     */
    @Override
    public List<String> update(List<T> params) {
        var ids = new LinkedList<String>();
        for (var t : params) {
            var id = t.getId();
            if (Tools.isEmpty(id)) {
                throw new BusinessException("获取不到ID，禁止保存到redis");
            }
            ids.add(id);
        }
        var dataRuleEnv = env(ModddelDataLineRule.class);
        dataRuleEnv.stripForbiddenFieldsFromParams(params);
        // 列权限规则：内存裁剪更新参数
        env(ModddelDataColumnRule.class).stripColumnFieldsFromParams(gainModelCode(), params);
        // 从 Redis 获取已有完整对象
        var redisKeys = redisKeys(ids);
        var existingDatas = gainRedisClient().get(List.of(redisKeys));
        var modelCode = gainModelCode();
        for (int i = 0; i < ids.size(); i++) {
            if (existingDatas == null || i >= existingDatas.size() || existingDatas.get(i) == null) {
                continue;
            }
            var existing = (T) Convertor.toModddel(modelCode, existingDatas.get(i).toString());
            mergeChanges(existing, params.get(i));
            params.set(i, existing);
        }
        return this.save(params);
    }

    /**
     * 将用户变更的字段合并到已有对象上。
     * 遵循"传值即更新"原则：仅合并非 null 的字段值。
     * _setNull 列表也会合并到已有对象上。
     *
     * @param existing 从 Redis 获取的已有完整对象
     * @param changes 用户传入的变更对象
     */
    private void mergeChanges(T existing, T changes) {
        var define = gainModel();
        for (var fieldKey : define.getFieldMap().keySet()) {
            if (Modddel.ID.equals(fieldKey)) {
                continue;
            }
            var field = define.getFieldMap().get(fieldKey);
            var value = changes.callGetter(field);
            if (value != null) {
                existing.callSetter(field, value);
            }
        }
        if (!Tools.isEmpty(changes.get_setNull())) {
            if (existing.get_setNull() == null) {
                existing.set_setNull(new ArrayList<>(changes.get_setNull()));
            } else {
                for (var f : changes.get_setNull()) {
                    if (!existing.get_setNull().contains(f)) {
                        existing.get_setNull().add(f);
                    }
                }
            }
        }
    }

    /**
     * 保存多条记录到 Redis 中。
     * 首先从每条记录中获取ID，然后构建对应的 Redis 键，最后保存数据到 Redis。
     * 记录以 JSON 格式保存到 Redis 中。
     *
     * @param params 待保存的记录列表。
     * @return 保存后的ID列表。
     */
    @Override
    public List<String> save(List<T> params) {
        var ids = new LinkedList<String>();
        for (var t : params) {
            var id = t.getId();
            if (Tools.isEmpty(id)) {
                throw new BusinessException("获取不到ID，禁止保存到redis");
            }
            ids.add(id);
        }
        var redisKeys = redisKeys(ids);
        var redisClient = gainRedisClient();
        var expire = redisExpire();
        if (expire == 0) {
            for (int i = 0; i < ids.size(); i++) {
                redisClient.set(redisKeys[i], Convertor.toJson(params.get(i)));
            }
        } else {
            for (int i = 0; i < ids.size(); i++) {
                redisClient.set(redisKeys[i], Convertor.toJson(params.get(i)), expire);
            }
        }

        return ids;
    }


    /**
     * 根据ID列表从 Redis 中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        var redisKeys = redisKeys(ids);
        this.gainRedisClient().del(redisKeys);
    }

    // ==================数据操作区 结束=================


    //====================数据查询区 四个方法实现=========================

    /**
     * 根据ID和指定字段从 Redis 中获取记录列表。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 匹配给定ID和字段的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        var redisKeys = redisKeys(ids);
        var redisDatas = gainRedisClient().get(List.of(redisKeys));
        if (Tools.isEmpty(redisDatas)) {
            return new ArrayList<>();
        }
        var modelCode = gainModel().getModelCode();
        var list = redisDatas.stream().filter(Objects::nonNull)
                .map(d -> (T) Convertor.toModddel(modelCode, d.toString()))
                .toList();
        var result = new ArrayList<>(list);
        // 应用数据规则后置过滤（Redis 不支持波兰表示法下推）
        result = new ArrayList<>(applyPostFilter(result));
        // 从 Redis 完整对象中剔除行规则禁用字段
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
        return result;
    }

    /**
     * 根据查询参数和指定字段从 Redis 中获取记录列表。
     *
     * @param param  指定条件。
     * @param config 查询配置。
     * @return 匹配给定查询参数和字段的记录列表。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        throw new CodingException("redis并不支持查询筛选功能，请使用者自己实现");
    }

    /**
     * 根据给定的波兰表示法和配置从 Redis 中获取记录列表。
     *
     * @param polish 用于查询的波兰表示法。
     * @param config 查询配置。
     * @return 匹配给定波兰表示法和字段的记录列表。
     */
    @Override
    public List<T> select(PolishNotation polish, PolishConfig config) {
        throw new CodingException("redis并不支持查询筛选功能，请使用者自己实现");
    }

    /**
     * 根据给定的波兰表示法统计记录数。
     *
     * @param polishNotation 用于查询的波兰表示法。
     * @return 匹配给定波兰表示法的记录数。
     */
    @Override
    public Long count(PolishNotation polishNotation) {
        throw new CodingException("脚手架不支持统计功能,keys xxx*命令全库扫描代价过大，请使用者自己酌情实现");
    }

    //==========================数据查询区域 结束====================================

}
