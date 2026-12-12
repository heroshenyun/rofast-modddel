package com.rofast.boot.core;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.env.support.InitData;
import com.rofast.boot.env.support.ModddelInitHelper;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.repository.DbRepository;
import com.rofast.boot.repository.MemoryRepository;
import com.rofast.boot.modddels.http.support.KeyValue;
import com.rofast.boot.i18n.I18nEnv;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.tools.InjectTools;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;



@SuppressWarnings({"rawtypes", "unused"})
@Log4j2
public abstract class Modddel<T extends Modddel> {

    @JsonIgnore
    public static final String ID = "id";

    @JsonIgnore
    private ModddelEnvironment _environment;

    @Getter
    private List<String> _setNull;

    public void set_setNull(List<String> _setNull) {
        this._setNull = new ArrayList<>(_setNull);
    }

    /**
     * 获取租户 ID。
     * 默认返回 null，子类可根据需要覆写实现。
     * 
     * @return 租户 ID，未启用租户隔离或子类未实现时返回 null
     */
    public String getTntId() {
        return null;
    }


    public abstract String getId();

    public abstract void setId(String id);

    protected MemoryRepository gainMemoryRepository() {
        return this._environment.getMemoryRepository();
    }

    protected DbRepository gainDbRepository() {
        return this._environment.getDbRepository();
    }

    protected RedisClient gainRedisClient() {
        return this._environment.getRedisClient();
    }

    protected void checkIdExists(List<String> ids) {
        if (Tools.isEmpty(ids)) {
            return;
        }
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        try {
            List<?> existingData = this.selectByIds(ids, ID);
            if (!existingData.isEmpty()) {
                throw new ParamDisallowedException(gainModelCode() + "数据库中已经存在相同ID" +ids);
            }
        } finally {
            ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE);
        }
    }

    /**
     * 通过调用 getter 方法获取当前模型实例的指定字段值。
     *
     * @param fieldKey 待获取字段的名称。
     * @return 指定字段的值。
     */
    public Object callGetter(String fieldKey) {
        var field = gainModel().getFieldMap().get(fieldKey);
        if (field == null) {
            throw new RuntimeException(gainModelCode() + "中不存在字段: " + fieldKey);
        }
        return callGetter(field);
    }

    public Object callGetter(IReadOnlyField field) {
        try {
            return field.getGetter().invoke(this);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 通过调用 setter 方法设置当前模型实例的指定字段值。
     *
     * @param field 待设置的字段。
     * @param value 待设置的字段值。
     */
    public void callSetter(IReadOnlyField field, Object value) {
        try {
            Method method = field.getSetter();
            Object converted = InjectTools.convertFieldValue(field, value);
            method.invoke(this, converted);
        } catch (InvocationTargetException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 从环境中获取指定类的模型实例。
     *
     * @param clazz 待获取模型对应的类。
     * @param <M>   待获取模型的类型。
     * @return 环境中指定模型类的实例。
     */
    public <M extends Modddel> M env(Class<M> clazz) {
        return this._environment.env(clazz);
    }

    /**
     * 从环境中获取指定模型编码的模型实例。
     *
     * @param modelCode 待获取模型的编码。
     * @return 环境中指定模型的实例。
     */
    public Modddel env(String modelCode) {
        return this._environment.env(modelCode);
    }

    /**
     * 从环境中获取指定类的实现实例。
     *
     * @param clazz 待获取实现对应的类。
     * @param <N>   待获取实现的类型。
     * @return 环境中指定实现类的实例。
     */
    public <N> N envImpl(Class<N> clazz) {
        return this._environment.envImpl(clazz);
    }

    public <N> N envImplOrNull(Class<N> clazz) {
        return this._environment.envImplOrNull(clazz);
    }

    /**
     * 从环境中获取指定模型编码的模型定义。
     *
     * @param modelCode 待获取模型的编码。
     * @return 环境中指定模型编码的模型定义。
     */
    public static IReadOnlyDefine gainModel(String modelCode) {
        return ModddelEnvironment.gainModel(modelCode);
    }

    public IReadOnlyDefine gainModel() {
        return ModddelEnvironment.gainModel(gainModelCode());
    }

    /**
     * 从当前类的注解中获取模型编码。
     *
     * @return 当前类的模型编码。
     */
    public String gainModelCode() {
        var domain = this.getClass().getAnnotation(DomainEntity.class);
        if (domain != null) {
            return domain.code();
        }
        var valueObj = this.getClass().getAnnotation(ValueObject.class);
        if (valueObj != null) {
            return valueObj.code();
        }

        return null;
    }

    public abstract Object call(String method, Object param);

    public void initData(InitData<T> initData) {
        ModddelInitHelper.initData(this, gainDbRepository(), initData);
    }

    /**
     * 模型注册后调用的方法。
     * 可以重写此方法来执行额外的设置或初始化任务。
     */
    public void runAfterRegister() {

    }

    public void initStructure() {

    }

    public String loadMaxId() {
        return null;
    }

    public void configEnvironment(ModddelEnvironment env) {
        this._environment = env;
    }

    //=====================快捷方法========================================

    /**
     * 向仓库中插入单条记录。
     *
     * @param param 待插入的记录。
     * @return 插入操作的结果，通常为插入记录的ID。
     */
    public abstract String insert(T param);

    /**
     * 更新仓库中的单条记录。
     *
     * @param param 待更新的记录。
     * @return 更新操作的结果，通常为更新记录的ID。
     */
    public abstract String update(T param);

    /**
     * 保存单条记录到仓库中。
     * 如果记录已存在则更新，否则插入。
     *
     * @param param 待保存的记录。
     * @return 保存操作的结果，通常为保存记录的ID。
     */
    public abstract String save(T param);

    /**
     * 根据ID从仓库中删除单条记录。
     *
     * @param id 待删除记录的ID。
     */
    public abstract void delete(String id);

    /**
     * 根据ID从仓库中获取单条记录。
     *
     * @param id 待获取记录的ID。
     * @return 获取到的记录。
     */
    public abstract T selectById(String id, String fields);

    public abstract T selectOne(PolishNotation polish, PolishFields fields);

    //====================== 基础方法==========================

    /**
     * 向仓库中插入多条记录。
     *
     * @param params 待插入的记录列表。
     * @return 已插入记录的ID列表。
     */
    public abstract List<String> insert(List<T> params);

    /**
     * 更新仓库中的多条记录。
     *
     * @param params 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    public abstract List<String> update(List<T> params);

    /**
     * 保存多条记录到仓库中。
     * 如果记录不存在则插入，否则更新。
     *
     * @param params 待保存的记录列表。
     * @return 已保存记录的ID列表。
     */
    public abstract List<String> save(List<T> params);

    /**
     * 根据ID列表从仓库中删除多条记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    public abstract void delete(List<String> ids);

    /**
     * 根据ID和指定字段从仓库中查询记录。
     *
     * @param id ID列表。
     * @param fields     待查询的指定字段。
     * @return 查询到的记录列表。
     */
    public abstract List<T> selectByIds(List<String> id, String fields);

    /**
     * 根据指定条件从仓库中查询记录。
     *
     * @param param  指定条件。
     * @param config 查询配置。
     * @return 查询到的记录列表。
     */
    public abstract List<T> selectList(T param, PolishConfig config);

    /**
     * 根据波兰表示法从仓库中查询记录。
     *
     * @param polish 用于查询的波兰表示法。
     * @param config 查询配置。
     * @return 查询到的记录列表。
     */
    public abstract List<T> select(PolishNotation polish, PolishConfig config);

    /**
     * 统计匹配给定波兰表示法的记录数。
     *
     * @param polishNotation 用于查询的波兰表示法。
     * @return 匹配的记录数。
     */
    public abstract Long count(PolishNotation polishNotation);



    //====================http入口===================

    /**
     * 向仓库中插入记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param params 待插入的记录列表。
     * @return 已插入记录的ID列表。
     */
    public List<String> httpInsert(List<T> params) {
        return insert(params);
    }

    /**
     * 更新仓库中的记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param params 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    public List<String> httpUpdate(List<T> params) {
        return update(params);
    }

    /**
     * 从仓库中删除记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param ids 待删除记录的ID列表。
     */
    public void httpDelete(List<String> ids) {
        delete(ids);
    }

    /**
     * 根据ID从仓库中查询记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param id 待查询记录的ID。
     * @param fields     待查询的字段列表。
     * @return 匹配ID的记录列表。
     */
    public List<T> httpSelectByIds(List<String> id, String fields) {
        if (fields == null ) {
            fields = String.join(",", gainModel().getDefaultFields());
        }
        return selectByIds(id, fields);
    }

    /**
     * 根据给定条件从仓库中查询记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param param  用于查询的条件。
     * @param config 查询配置。
     * @return 匹配条件的记录列表。
     */
    public List<T> httpSelectList(T param, PolishConfig config) {
        if(config.getFields().getDirectFieldList().isEmpty()) {
            config.fields(gainModel().getDefaultFields());
        }
        return selectList(param, config);
    }

    /**
     * 根据波兰表示法从仓库中查询记录。
     * 此方法通常由外部 HTTP 请求调用。
     *
     * @param polish 用于查询的波兰表示法条件。
     * @param config 查询配置。
     * @return 匹配波兰表示法条件的记录列表。
     */
    public List<T> httpSelect(PolishNotation polish, PolishConfig config) {
        if (config.getFields() == null || config.getFields().getDirectFieldList().isEmpty()) {
            config.fields(gainModel().getDefaultFields());
        }
        return select(polish, config);
    }

    public Long httpCount(PolishNotation polishNotation) {
        return count(polishNotation);
    }

    //========数据规则过滤（委托到 ModddelDataRule 静态方法） ==========================

    /**
     * 通过 AND 合并数据规则表达式来应用数据规则过滤。
     * 此方法将数据过滤器树的内容（leftNode/rightNode）添加到原始波兰表示法中，
     * 避免根节点产生重复的 "WHERE" 关键字。
     *
     * @param polishNotation 原始查询条件。如果为 null，将创建新的空波兰表示法。
     * @return 合并了数据规则过滤的波兰表示法，如果没有适用的过滤器则返回原始表示法。
     */
    public PolishNotation applyDataFilter(PolishNotation polishNotation) {
        return ModddelDataLineRule.applyDataFilter(this, polishNotation);
    }

    /**
     * 检查更新/删除操作的写权限。
     * 此方法通过ID查询数据，依赖已有的读取权限检查。
     * 如果数据可以被检索到，说明用户有访问（从而修改）的权限。
     *
     * @param ids 待检查权限的ID列表。
     * @throws OperationDisallowedException 如果任何ID因数据规则无法访问。
     */
    protected void checkWritePermission(List<String> ids) {
        ModddelDataLineRule.checkWritePermission(this, ids);
    }

    /**
     * 使用数据规则表达式通过 PolishNotation.test() 对结果列表进行后置过滤。
     * 用于不支持波兰表示法下推的存储类型（如 Redis）。
     *
     * @param list 待过滤的查询结果。
     * @return 过滤后的列表，如果没有适用的过滤器则返回原始列表。
     */
    protected List<T> applyPostFilter(List<T> list) {
        return ModddelDataLineRule.applyPostFilter(this, list);
    }


    //========i18n ==========================

    /**
     * 根据当前语言设置翻译给定的字符串。
     *
     * @param t 待翻译的字符串。
     * @return 翻译后的字符串。
     */
    protected String t(String t) {
        var modelCode = gainModelCode();
        var methods = Thread.currentThread().getStackTrace();
        var methodName = methods[2].getMethodName();
        var lang = ThreadLocalTools.getLang();
        return I18nEnv.translate(modelCode, methodName, lang, t);
    }

    /**
     * excel标题列设置，导入导出之前会先调用该方法
     * @param unMapColumnEntries 未映射的标题列
     * @param fieldMap 模型所有字段表
     * @param numMapField 数字映射字段表，可操作的数据，键=unMapColumnEntries中的键， 值等于fieldMap中的值
     */
    public void excelImportColumns(List<Map.Entry<Integer,String>> unMapColumnEntries, Map<String, IReadOnlyField> fieldMap, Map<Integer, IReadOnlyField> numMapField) {

    }

    public void excelExportColumns(Map<String, IReadOnlyField> allFields, List<KeyValue> columns) {
        columns.removeIf(kv -> Tools.eq(kv.key(), "创建人ID", "创建人名称", "创建时间", "更新人ID", "更新人名称", "更新时间", "删除时间"));
    }

    /**
     * excel中，读取excel但是找不到字段设置的，这里补充设置一下
     * @param index 列下标，从0开始
     * @param columnName 列名
     * @param value 列值
     * @return true：无需后续脚手架映射， false：后续脚手架继续映射，String或者其他 error信息 注意： 直接引用字段设置，比如： this.userName = value
     * 该方法可以平替setter， 会早于脚手架调用，如果返回true，则脚手架不会再调用字段默认setter
     *
     */
    public Object excelImportSetter(Integer index, String columnName, String value) {
        return false;
    }

    /**
     * excel导出设置每一行每一个单元格的字段
     * @param column 列，由列名 x 获取方法构成，轻易别乱动
     * @param value 脚手架给出的默认值
     * @return 返回值，即将会被写到文件里面的值，默认就是value
     * 该方法可以会在调用完getter（如果有）后调用，所以优先级高于getter
     * 注意，可以直接引用字段， 比如 return  this.quantity * this.price
     */
    public Object excelExportGetter(KeyValue column, Object value) {
        return value;
    }

    /**
     * excel导入
     * @param datas 脚手架整理好的待导入的数据
     */
    public void excelImport(List<T> datas) {
        insert(datas);
    }

    @Override
    @SuppressWarnings("unchecked")
    public T clone() throws CloneNotSupportedException {
        // Object.clone() 返回当前实例的浅拷贝，运行时类型即 this.getClass()，
        // 子类均声明为 Modddel<自身>，故 (T) 转换必然安全，仅需抑制泛型擦除导致的未检查警告。
        return (T) super.clone();
    }


}
