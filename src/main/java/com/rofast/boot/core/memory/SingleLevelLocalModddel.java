package com.rofast.boot.core.memory;

import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.ResourceExistsException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.data.ModddelDataColumnRule;
import com.rofast.boot.modddels.data.ModddelDataPreparer;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 单层内存模型的基类，
 * 提供基本功能并继承 {@link LocalModddel} 类。
 * 它包含插入、更新和检索单层内存模型中数据的方法。
 *
 * @param <T> 此内存模型管理的实体类型，继承 {@link SingleLevelLocalModddel}。
 */
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
@Getter
@Setter
@ToString
@Log4j2
public abstract class SingleLevelLocalModddel<T extends SingleLevelLocalModddel> extends LocalModddel<T> {


    /**
     * 向当前内存模型中插入单条记录。
     *
     * @param data 待插入的记录。
     * @return 已插入记录的ID。
     */
    @Override
    public String insert(T data) {
        var ids = this.insert(List.of(data));
        return ids.get(0);
    }

    /**
     * 更新当前内存模型中的单条记录。
     *
     * @param data 待更新的记录。
     * @return 已更新记录的ID。
     */
    @Override
    public String update(T data) {
        var ids = this.update(List.of(data));
        return ids.get(0);
    }

    /**
     * 保存单条记录到当前内存模型中。
     * 数据不存在时插入，存在时更新。
     *
     * @param data 待保存的记录。
     * @return
     */
    public String save(T data) {
        var ids = this.save(List.of(data));
        return ids.get(0);
    }

    /**
     * 根据ID从当前内存模型中删除单条记录。
     *
     * @param id 待删除记录的ID。
     */
    @Override
    public void delete(String id) {
        this.delete(Collections.singletonList(id));
    }

    /**
     * 根据ID从当前内存模型中获取单条记录。
     *
     * @param id 待获取记录的ID。
     * @return 获取到的记录。如果未找到记录则返回 null。
     */
    @Override
    public T selectById(String id, String fields) {
        if (id == null) {
            log.warn("selectById id cannot be null");
            return null;
        }
        var list = this.selectByIds(List.of(id), null);
        return Tools.isEmpty(list) ? null : list.get(0);
    }



    @Override
    public T selectOne(PolishNotation polishNotation, PolishFields fields) {
        var list = this.select(polishNotation, PolishConfig.of(0, 1).fields(fields));
        return Tools.isEmpty(list) ? null : list.get(0);
    }


    /**
     * 根据给定的波兰表示法从当前内存模型中获取单条记录。
     *
     * @param polish 用于查询的波兰表示法。
     * @return 获取到的记录。如果未找到记录则返回 null。
     */
    public T selectOne(String polish) {
        var list = this.select(new PolishNotation(polish), PolishConfig.of());
        return Tools.isEmpty(list) ? null : list.get(0);
    }


    /**
     * 向当前内存模型中插入多条记录。
     *
     * @param datas 待插入的记录列表。
     * @return 已插入记录的ID列表。
     */
    @Override
    public List<String> insert(List<T> datas) {
        var model = this.gainModel();
        var preparer = this.env(ModddelDataPreparer.class);
        var ids = preparer.checkOrGenId(model, datas);
        preparer.validCheckForInsert(model, datas);
        preparer.setDefaultValueForInsert(model, datas);
        
        // 临时设置跳过数据规则标志，确保进行全表扫描检查ID重复
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        try {
            List<String> exists = this.gainMemoryRepository().exists(model, ids, null);
            if (!exists.isEmpty()) {
                throw new ResourceExistsException("已经有相同ID的资源存在" + exists);
            }
        } finally {
            ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE);
        }
        
        List<LocalModddel> list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            return this.gainMemoryRepository().insert(model, list);
        } catch (CloneNotSupportedException e) {
            log.error("有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型");
        }
    }

    @Override
    public List<String> update(List<T> datas) {
        var model = this.gainModel();
        var preparer = this.env(ModddelDataPreparer.class);
        preparer.checkIdAndTrim(model, datas);
        preparer.validCheckForUpdate(model, datas);
        preparer.setDefaultValueForUpdate(model, datas);
        var ids = datas.stream().map(Modddel::getId).filter(Objects::nonNull).collect(Collectors.toList());
        // 检查写权限
        checkWritePermission(ids);
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromParams(datas);
        // 列权限规则：内存裁剪更新参数
        env(ModddelDataColumnRule.class).stripColumnFieldsFromParams(gainModelCode(), datas);
        //检测是否有相同ID的资源存在
        List<String> exists = this.gainMemoryRepository().exists(model, ids, null);
        if (exists.size() != ids.size()) {
            throw new ResourceExistsException("在数据库找不到对应资源" + ids + ", exists:" + exists);
        }
        List<LocalModddel> list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            var define = gainModel();
            return this.gainMemoryRepository().update(define, list);
        } catch (CloneNotSupportedException e) {
            log.error("有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型");
        }
    }

    @Override
    public List<String> save(List<T> datas) {
        var preparer = this.env(ModddelDataPreparer.class);
        var model = gainModel();
        var ids = preparer.checkOrGenId(model, datas);
        preparer.validCheckForInsert(model, datas);
        preparer.setDefaultValueForInsert(model, datas);
        List<LocalModddel> list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            var define = gainModel();
            return this.gainMemoryRepository().save(define, list);
        } catch (CloneNotSupportedException e) {
            log.error("有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型");
        }
    }

    /**
     * 根据ID从当前内存模型中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        // 检查写权限
        checkWritePermission(ids);
        var define = gainModel();
        this.gainMemoryRepository().delete(define, ids);
    }


    /**
     * 根据ID和指定字段从当前内存模型中获取记录。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 获取到的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        var define = gainModel();
        var list = this.gainMemoryRepository().getByIds(define, ids);
        var result = list.stream().map(v -> (T) v).collect(Collectors.toList());
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
        return result;
    }

    /**
     * 根据指定条件和配置从当前内存模型中查询记录列表。
     *
     * @param param  指定条件。
     * @param config 查询配置。
     * @return 查询到的记录列表。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        var define = gainModel();
        var list = this.gainMemoryRepository().selectList(define, param, config);
        return list.stream().map(v -> (T) v).collect(Collectors.toList());
    }

    /**
     * 使用波兰表示法根据指定配置从当前内存模型中查询记录列表。
     *
     * @param polishNotation 用于查询的波兰表示法。
     * @param config         查询配置。
     * @return 查询到的记录列表。
     */
    @Override
    public List<T> select(PolishNotation polishNotation, PolishConfig config) {
        var define = gainModel();
        polishNotation = applyDataFilter(polishNotation);
        var list = this.gainMemoryRepository().selectByPolish(define, polishNotation, config);
        var result = list.stream().map(v -> (T) v).collect(Collectors.toList());
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
        return result;
    }

    @Override
    public Long count(PolishNotation polishNotation) {
        var define = gainModel();
        polishNotation = applyDataFilter(polishNotation);
        return this.gainMemoryRepository().countByPolish(define, polishNotation);
    }




}
