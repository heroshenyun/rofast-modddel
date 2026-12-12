package com.rofast.boot.core.db;

import com.rofast.boot.modddels.data.ModddelDataColumnRule;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.Tools;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;

import java.util.*;

/**
 * 带 Redis 支持的数据库模型基类。
 * 它继承 DbModddel 类，提供了与 Redis 操作相关的额外功能。
 *
 * @param <T> 继承 DbModddelWithRedis 的模型类类型。
 */
@Getter
@Setter
@ToString
@Log4j2
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class DbModddelWithRedis<T extends DbModddelWithRedis> extends DbModddel<T> {


    /**
     * 根据ID列表生成 Redis 键。
     *
     * @param params 用于生成 Redis 键的ID列表。
     * @return 与提供的ID对应的 Redis 键列表。
     */
    protected String[] redisKeys(List<String> params) {
        var modelCode = gainModelCode();
        var keys = new String[params.size()];
        for (int i = 0; i < params.size(); i++) {
            keys[i] = modelCode + ":" + params.get(i);
        }
        return keys;
    }

    /**
     * 设置 Redis 键的默认过期时间。
     *
     * @return 默认过期时间（秒）。
     */
    protected Long redisExpire() {
        return 24 * 60 * 60L;
    }

    /**
     * 更新 Redis 和数据库中的记录列表。
     *
     * @param params 待更新的记录列表。
     * @return 已更新的 Redis 键列表。
     */
    @Override
    public List<String> update(List<T> params) {
        // 检查写权限
        var redisKeys = redisKeys(params.stream().map(DbModddel::getId).toList());
        this.gainRedisClient().del(redisKeys);
        var ids = super.update(params);
        this.gainRedisClient().del(redisKeys);
        return ids;
    }

    /**
     * 根据ID列表从 Redis 和数据库中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        // 检查写权限
        checkWritePermission(ids);

        var redisKeys = redisKeys(ids);
        this.gainRedisClient().del(redisKeys);
        super.delete(ids);
        this.gainRedisClient().del(redisKeys);
    }

    /**
     * 根据ID从 Redis 或数据库中查询记录，支持可选的字段选择。
     * 如果指定记录在 Redis 中不存在，将从数据库中获取并存储到 Redis 中以供后续请求使用。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 匹配给定ID和字段的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        if(Tools.isEmpty(ids)) {
            return new ArrayList<>();
        }
        //如果字段中需要查询关联字段，则不走缓存
        if (fields != null && fields.contains(".")) {
            return super.selectByIds(ids, fields);
        }

        var model = gainModel();
        List<Object> res = this.gainRedisClient().get(List.of(redisKeys(ids)));
        res = res == null ? new ArrayList<>() : res;
        res.removeIf(Objects::isNull);
        //全部命中
        if (res.size() == ids.size()) {
            var modelCode = model.getModelCode();
            var list = res.stream()
                    .map(i -> (T) Convertor.toModddel(modelCode, i.toString()))
                    .toList();
            var result = new ArrayList<>(list);
            // 应用数据规则后置过滤（Redis 缓存数据未经过滤）
            result = new ArrayList<>(applyPostFilter(result));
            // 从 Redis 缓存完整对象中剔除行规则禁用字段
            env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
            // 列权限规则：内存裁剪查询结果字段
            env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
            return result;
        }
        //否则都从数据库去加载
        var allFields = String.join(",", gainModel().getDefaultFields());
        var dbDatas = super.selectByIds(ids, allFields);
        if (Tools.isEmpty(dbDatas)) {
            return new ArrayList<>();
        }
        //再次加载到缓存中
        for (var dbData : dbDatas) {
            log.info("再次加载到缓存中!" + dbData);
            var key = redisKeys(List.of(dbData.getId()))[0];
            gainRedisClient().set(key, Convertor.toJson(dbData), redisExpire());
        }
        return dbDatas;
    }
}
