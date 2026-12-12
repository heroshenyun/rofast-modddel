package com.rofast.boot.core.memory;


import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.data.ModddelDataColumnRule;
import com.rofast.boot.modddels.data.ModddelDataPreparer;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.core.memory.support.DoubleLevel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.common.exceptions.CodingException;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.common.exceptions.ResourceExistsException;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.common.anno.DomainEntity;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 双层内存模型的基类，继承 {@link LocalModddel} 类。
 * 它提供了以分层方式管理和操作数据的功能，
 * 支持添加、删除和查询实体等操作。
 *
 * @param <T> 此内存模型管理的实体类型，继承 {@link DoubleLevelLocalModddel}。
 */
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
@Log4j2
public abstract class DoubleLevelLocalModddel<T extends DoubleLevelLocalModddel> extends LocalModddel<T>
        implements DoubleLevel<T> {

    /**
     * 该字段存储实体的临时分类值。
     */
    @JsonIgnore
    protected String __categoryValue;

    /**
     * 设置当前实体的分类。
     *
     * @param category 待设置的分类值。
     * @return 设置了分类的实体本身。
     */
    @Override
    public T withCategory(String category) {
        this.__categoryValue = category;
        return (T) this;
    }

    /**
     * 从当前实体对应的类中获取分类键。
     *
     * @return 实体的分类键值。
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
     * 获取实体的分类值。
     * 如果未显式设置分类值（{@code __categoryValue} 字段为 null），
     * 将尝试通过模型中定义的 getter 方法从实体的字段中获取。
     *
     * @return 实体的分类值。
     */
    @Override
    public String gainCategory() {
        //  显式传入优先
        return this.__categoryValue != null ? this.__categoryValue :
                (String) this.callGetter(this.gainCategoryFieldKey());
    }


    /**
     * 向内存模型中插入一条记录。
     *
     * @param data 待插入的记录。
     * @return 已插入记录的ID。如果插入失败则返回 null。
     */
    @Override
    public String insert(T data) {
        var ids = this.insert(List.of(data));
        return Tools.isEmpty(ids) ? null : ids.get(0);
    }

    /**
     * 更新内存模型中的一条记录。
     *
     * @param data 待更新的记录。
     * @return 已更新记录的ID。如果更新失败则返回 null。
     */
    @Override
    public String update(T data) {
        var ids = this.update(List.of(data));
        return Tools.isEmpty(ids) ? null : ids.get(0);
    }

    /**
     * 保存一条记录到内存模型中。
     * 数据不存在时插入，存在时更新。
     *
     * @param data 待保存的记录。
     * @return 已保存记录的ID。如果保存失败则返回 null。
     */
    @Override
    public String save(T data) {
        var ids = this.save(List.of(data));
        return Tools.isEmpty(ids) ? null : ids.get(0);
    }

    /**
     * 根据ID从内存模型中删除一条记录。
     *
     * @param id 待删除记录的ID。
     */
    @Override
    public void delete(String id) {
        if (id == null) {
            log.warn("delete id cannot be null");
        }
        assert id != null;
        this.delete(List.of(id));
    }

    /**
     * 根据ID从内存模型中获取一条记录。
     *
     * @param id 待获取记录的ID。
     * @param fields     待获取的字段。如果为 null，则获取所有字段。
     * @return 获取到的记录。如果记录不存在则返回 null。
     */
    @Override
    public T selectById(String id, String fields) {
        if (id == null) {
            log.warn("selectById id cannot be null");
            return null;
        }
        List<T> list = this.selectByIds(List.of(id), fields);
        return Tools.isEmpty(list) ? null : list.get(0);
    }

    /**
     * 根据给定的波兰表示法和指定字段从内存模型中获取一条记录。
     *
     * @param notation 用于查询的波兰表示法。
     * @param field    待获取的字段。如果为 null，则获取所有字段。
     * @return 获取到的记录。如果记录不存在则返回 null。
     */
    @Override
    public T selectOne(PolishNotation notation, PolishFields field) {
        field = field == null ? new PolishFields(gainModel().getDefaultFields()) : field;
        var list = this.select(notation, PolishConfig.of(0, 1).fields(field));
        return Tools.isEmpty(list) ? null : list.get(0);
    }

    /**
     * 向内存模型中插入多条记录。
     *
     * @param datas 待插入的记录列表。
     * @return 已插入记录的ID列表。
     */
    @Override
    public List<String> insert(List<T> datas) {

        if (Tools.isEmpty(datas)) {
            return new ArrayList<>();
        }

        String category = parseAndSetCategory(datas.get(0));
        IReadOnlyDefine define = gainModel();
        for (var data : datas) {
            if (!category.equals(data.gainCategory())) {
                throw new ParamDisallowedException(
                        "双层模型批量更新的时候,分类值必须都是相同的:" + category + "," + data.gainCategory());
            }
        }
        var preparer = this.env(ModddelDataPreparer.class);
        var ids = preparer.checkOrGenId(define, datas);
        preparer.validCheckForInsert(define, datas);
        preparer.setDefaultValueForInsert(define, datas);
        //检测是否有相同ID的资源存在
        List<String> exists = this.gainMemoryRepository().exists(define, ids, __categoryValue);
        if (!exists.isEmpty()) {
            throw new ResourceExistsException("已经有相同ID的资源存在" + exists);
        }
        var list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            return this.gainMemoryRepository().insert(define, list);
        } catch (CloneNotSupportedException e) {
            log.error("insert报错：", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型");
        }
    }

    /**
     * 更新内存仓库中的记录。
     *
     * @param datas 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    @Override
    public List<String> update(List<T> datas) {

        if (Tools.isEmpty(datas)) {
            return new ArrayList<>();
        }

        String category = parseAndSetCategory(datas.get(0));
        IReadOnlyDefine define = gainModel();
        for (var data : datas) {
            if (!category.equals(data.gainCategory())) {
                throw new ParamDisallowedException(
                        "双层模型批量更新的时候,分类值必须都是相同的:" + category + "," + data.gainCategory());
            }
        }
        var preparer = this.env(ModddelDataPreparer.class);
        preparer.checkIdAndTrim(define, datas);
        preparer.validCheckForUpdate(define, datas);
        preparer.setDefaultValueForUpdate(define, datas);
        var ids = datas.stream().map(Modddel::getId).filter(Objects::nonNull).collect(Collectors.toList());
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromParams(datas);
        // 列权限规则：内存裁剪更新参数
        env(ModddelDataColumnRule.class).stripColumnFieldsFromParams(gainModelCode(), datas);
        //检测是否有相同ID的资源存在
        List<String> exists = this.gainMemoryRepository().exists(define, ids, null);
        if (exists.size() != datas.size()) {
            throw new ResourceExistsException("在数据库找不到对应资源" + ids + ", exists:" + exists);
        }
        var list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            return this.gainMemoryRepository().update(define, list);
        } catch (CloneNotSupportedException e) {
            log.error("update报错：", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型"
            );
        }
    }

    /**
     * 更新当前对象的临时分类值，并返回更新后的临时分类值。
     *
     * @param data 用于更新当前对象临时分类值的对象。
     * @return 当前对象更新后的临时分类值。
     */
    private String parseAndSetCategory(T data) {
        if (this.__categoryValue == null) {
            this.__categoryValue = data.gainCategory();
        }
        return this.__categoryValue;
    }

    /**
     * 保存多条记录到内存模型中。
     *
     * @param datas 待保存的记录列表。
     * @return 保存记录后的ID列表。
     */
    @Override
    public List<String> save(List<T> datas) {

        if (Tools.isEmpty(datas)) {
            return new ArrayList<>();
        }

        String category = parseAndSetCategory(datas.get(0));
        IReadOnlyDefine define = gainModel();
        for (var data : datas) {
            if (!category.equals(data.gainCategory())) {
                throw new ParamDisallowedException(
                        "双层模型批量更新的时候,分类值必须都是相同的:" + category + "," + data.gainCategory()
                );
            }

        }
        var preparer = this.env(ModddelDataPreparer.class);
        preparer.checkOrGenId(define, datas);
        preparer.validCheckForInsert(define, datas);
        preparer.setDefaultValueForInsert(define, datas);

        List<LocalModddel> list = datas.stream().map(d -> (LocalModddel) d).collect(Collectors.toList());
        try {
            return this.gainMemoryRepository().save(define, list);
        } catch (CloneNotSupportedException e) {
            log.error("save报错：", e);
            throw new ConfigException(
                    "有对象不支持克隆,怀疑您在模型上配置的@ListField类型的字段的类型不是MemoryModddel类型"
            );
        }
    }

    /**
     * 根据ID列表从仓库中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        if (this.__categoryValue == null) {
            throw new CodingException("双层内存模型的列表查询必须传入分类值");
        }
        IReadOnlyDefine define = gainModel();
        this.gainMemoryRepository().delete(define, ids, this.__categoryValue);
    }

    /**
     * 根据ID列表从仓库中查询记录。
     * <br/>
     * 必须提前设置 {@code __categoryValue} 字段值。
     *
     * @param ids    待查询的ID列表。
     * @param fields 待查询的字段。在内存模型中，此参数无效。
     * @return 查询到的记录列表。
     * 这是数据的副本，可以随意修改而不影响内存中的数据。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        if (this.__categoryValue == null) {
            throw new CodingException("双层内存模型的列表查询必须传入分类值");
        }
        IReadOnlyDefine define = gainModel();
        var list = this.gainMemoryRepository().getByIds(define, ids, this.__categoryValue);
        var result = list.stream().map(v -> (T) v).collect(Collectors.toList());
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
        return result;
    }

    /**
     * 根据指定条件和配置从仓库中查询记录。
     *
     * @param param  查询条件，强烈建议包含临时分类值。
     * @param config 与数据量相关的配置将生效。
     * @return 查询到的记录列表。
     * 这是数据的副本，可以随意修改而不影响内存中的数据。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        IReadOnlyDefine define = gainModel();
        var list = this.gainMemoryRepository().selectList(define, param, config);
        return list.stream().map(v -> (T) v).collect(Collectors.toList());
    }

    /**
     * 根据指定的波兰表示法和配置从仓库中查询记录。
     * <br/>
     * 建议传入包含分类相关的波兰表示法；
     * 否则将导致哈希表第二层的全表扫描。
     *
     * @param polish 波兰表示法。强烈建议包含与分类相关的波兰表示法；
     * @param config 与数据量相关的配置将生效。
     * @return 查询到的记录列表。
     * 这是数据的副本，可以随意修改而不影响内存中的数据。
     */
    @Override
    public List<T> select(PolishNotation polish, PolishConfig config) {
        IReadOnlyDefine define = gainModel();
        polish = applyDataFilter(polish);
        var list = this.gainMemoryRepository().selectByPolish(define, polish, config);
        var result = list.stream().map(v -> (T) v).collect(Collectors.toList());
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromResults(result);
        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), result);
        return result;
    }


    /**
     * 根据指定的波兰表示法查询仓库中的记录总数。
     *
     * @param polishNotation 波兰表示法。应包含与分类相关的波兰表示法；
     * @return 记录总数。
     */
    @Override
    public Long count(PolishNotation polishNotation) {
        IReadOnlyDefine define = gainModel();
        polishNotation = applyDataFilter(polishNotation);
        return this.gainMemoryRepository().countByPolish(define, polishNotation);
    }




}

