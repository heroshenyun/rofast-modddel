package com.rofast.boot.core.db;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DbIndex;
import com.rofast.boot.common.anno.field.TimeField;
import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.common.exceptions.TooManyDataException;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.core.db.handler.Transaction;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.data.ModddelDataColumnRule;
import com.rofast.boot.modddels.data.ModddelDataLineRule;
import com.rofast.boot.modddels.data.ModddelDataPreparer;
import com.rofast.boot.modddels.db.DbStructure;
import com.rofast.boot.modddels.embed.interfaze.EmbeddingModel;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.env.support.StorageType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.core.db.handler.AbstractMultiQueryHandler;
import com.rofast.boot.core.db.handler.MultiQueryV1Handler;
import com.rofast.boot.core.db.handler.MultiQueryV2Handler;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.common.anno.NeverUpdate;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.log4j.Log4j2;

import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 所有数据库模型类的基类。
 * 它提供了创建、更新和删除记录的基本功能。
 * 它还包含创建时间、创建人ID和创建人名称等字段。
 * 可以继承此类来添加应用程序特定的更多功能。
 *
 * @param <T> 继承此类的类型
 */

@Getter
@Setter
@ToString
@Log4j2
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class DbModddel<T extends DbModddel> extends LocalModddel<T> {


    /**
     * 记录创建者的ID。
     * 每条数据都需要记录其创建者的信息。
     * 此字段在数据创建时会被赋值，之后不允许修改。
     */
    @Comment("内部维护，传值无效，无法从外部修改")
    @NeverUpdate
    @DbIndex
    @StringField(name = "创建人ID")
    private String crtId;

    @Comment("内部维护，传值无效，无法从外部修改")
    @NeverUpdate
    @StringField(name = "创建人名称")
    private String crtBy;

    @Comment("内部维护，传值无效，无法从外部修改")
    @NeverUpdate
    @DbIndex
    @TimeField(name = "创建时间")
    private LocalDateTime crtAt;

    @Comment("内部维护，传值无效，无法从外部修改")
    @StringField(name = "更新人ID")
    private String updId;

    @Comment("内部维护，传值无效，无法从外部修改")
    @StringField(name = "更新人名称")
    private String updBy;

    @Comment("内部维护，传值无效，无法从外部修改")
    @TimeField(name = "更新时间")
    private LocalDateTime updAt;


    @Comment("内部维护，传值无效，无法从外部修改")
    @NeverUpdate
    @TimeField(name = "删除时间")
    private LocalDateTime delAt;

    @Comment("内部维护，框架自动注入，多租户隔离时使用")
    @NeverUpdate
    @StringField(name = "租户ID", length = 64)
    private String tntId;

    /**
     * 使用指定的 SQL 语句从数据库中查询数据。
     *
     * @param sql 待执行的 SQL 语句。
     * @return 表示查询结果的 Map 列表。
     */
    public List<Map<String, Object>> query(String sql, Object ... params) {
        return this.gainDbRepository().query(sql, params);
    }
    public int exeDML(String sql, Object ... params) {
        return this.gainDbRepository().exeDML(sql, params);
    }

    /**
     * 向数据库中插入一条记录。
     *
     * @param t 待插入的记录。
     * @return 已插入记录的ID。
     */
    @Override
    public String insert(T t) {
        List<String> ids = this.insert(Collections.singletonList(t));
        return ids.get(0);
    }

    /**
     * 更新数据库中的一条记录。
     *
     * @param t 待更新的记录。
     * @return 已更新记录的ID。
     */
    @Override
    public String update(T t) {
        List<String> ids = this.update(Collections.singletonList(t));
        return ids.get(0);
    }

    /**
     * 保存一条记录到数据库中。
     * 如果记录已存在则更新，否则插入。
     *
     * @param t 待保存的记录。
     * @return 已保存记录的ID。
     */
    @Override
    public String save(T t) {
        List<String> ids = this.save(Collections.singletonList(t));
        return ids.get(0);
    }

    /**
     * 根据ID从数据库中删除一条记录。
     *
     * @param id 待删除记录的ID。
     */
    @Override
    public void delete(String id) {
        this.delete(Collections.singletonList(id));
    }

    /**
     * 根据ID从数据库中获取一条记录。
     *
     * @param id 待获取记录的ID。
     * @return 从数据库中获取到的记录，如果不存在则返回 null。
     */
    @Override
//    @i18n({"按照ID:","去查找,发现不止一条数据,而ID应该是唯一的?"})
    public T selectById(String id, String fields) {
        List<T> res = this.selectByIds(Collections.singletonList(id), fields);
        return switch (res.size()) {
            case 0 -> null;
            case 1 -> (T) res.get(0);
            default -> throw new TooManyDataException(
                    "按照ID:" + id + "去查找,发现不止一条数据,而ID应该是唯一的?");
        };
    }


    /**
     * 根据指定的波兰表示法和字段从数据库中获取一条记录。
     *
     * @param polish 用于查询的波兰表示法。
     * @param fields 待获取的字段。如果为 null，则获取所有字段。
     * @return 从数据库中获取到的记录，如果不存在则返回 null。
     */
    @Override
    public T selectOne(PolishNotation polish, PolishFields fields) {
        PolishFields f = fields == null ? new PolishFields(gainModel().getDefaultFields()) : fields;
        var res = this.select(polish, PolishConfig.of(0, 1).fields(f));
        return res.isEmpty() ? null : res.get(0);
    }

    /**
     * 根据指定的波兰表示法和参数从数据库中查询多条记录。
     *
     * @param polishStr 用于查询的波兰表示法字符串。
     * @param params    查询中使用的参数。
     *                  如果传入类型为 {@link Modddel} 或 {@link java.util.Map} 的参数，
     *                  它们将被视为需要替换 polishStr 中 {@code {field}} 字段的参数。
     *                  如果传入 {@link PolishConfig}，它将作为查询参数（如数据量、选中字段等）带入后续查询。
     * @return 从数据库中查询到的记录列表，如果不存在则返回空列表。
     */
    public List<T> selectAll(String polishStr, Object... params) {
        if (Tools.isEmpty(polishStr)) {
            throw new BusinessException(ModddelError.PARAM_INVALID, "selectAll不接受空的查询条件");
        }
        PolishNotation polish = new PolishNotation(polishStr);
        PolishConfig config = null;
        for(var obj : params) {
            if (obj instanceof Modddel) {
                polish = polish.build((Modddel) obj);
            } else if (obj instanceof Map) {
                polish = polish.build((Map) obj);
            } else if (obj instanceof PolishConfig) {
                config = (PolishConfig) obj;
            }else if(obj instanceof PolishFields fields) {
                if(config == null) {
                    config = PolishConfig.all().fields(fields);
                } else {
                    config.fields(fields);
                }
            }else if(obj instanceof String fields) {
                if(config == null) {
                    config = PolishConfig.all().fields(fields);
                } else {
                    config.fields(fields);
                }
            }
        }
        return this.select(polish, config == null ? PolishConfig.all() : config);
    }

    /**
     * 向数据库中插入多条记录。
     * 首先检查列表中是否有重复的ID，如果有重复则抛出异常。
     * 然后将每条记录转换为 {@link DbModddel} 对象并插入数据库。
     *
     * @param datas 待插入的记录列表。
     * @return 数据库为每条插入记录生成的ID列表。
     */
    @Override
    public List<String> insert(List<T> datas) {
        IReadOnlyDefine define = this.gainModel();
        var preparer = this.env(ModddelDataPreparer.class);
        var ids = preparer.checkOrGenId(define, datas);
        if (Tools.eq(define.getIdFrom(), IdSource.EXTERNAL)) {
            checkIdExists(ids);
        }
        autoEmbedVectorFieldsForInsert(define, datas);
        preparer.validCheckForInsert(define, datas);
        preparer.setDefaultValueForInsert(define, datas);
        gainMultiQueryHandler().checkOne2OneExclusivity(define, datas, true);
        List<DbModddel> list = datas.stream().peek(v -> {
            String auditBy = ThreadLocalTools.gainAuditBy();
            if (auditBy != null) {
                v.setCrtBy(auditBy);
            }
            if (ThreadLocalTools.getUserId() != null) {
                v.setCrtId(ThreadLocalTools.getUserId());
            }
            if (Boolean.TRUE.equals(define.getTenantIsolated()) && ThreadLocalTools.getTntId() != null) {
                v.setTntId(ThreadLocalTools.getTntId());
            }
            v.setCrtAt(LocalDateTime.now());
            v.setDelAt(Tools.NOT_DEL_TIME);
        }).collect(Collectors.toList());
        var count  =  this.gainDbRepository().insert(define, list);
        if (count <= 0) {
            throw new SystemException("新增异常,请自行检查"+gainModelCode()+"IDS是否存在:" + ids);
        }
        return ids;
    }

    /**
     * 更新数据库中的多条记录。
     * 设置更新人名称和时间，检查ID是否存在，并更新数据库中的记录。
     *
     * @param params 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    @Override
    public List<String> update(List<T> params) {
        IReadOnlyDefine define = this.gainModel();
        var ids = params.stream().map(Modddel::getId).filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if(ids.size() != params.size()) {
            throw new ParamDisallowedException("更新的时候每个模型都必须传递ID");
        }
        checkWritePermission(ids);
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromParams(params);
        // 列权限规则：内存裁剪更新参数
        env(ModddelDataColumnRule.class).stripColumnFieldsFromParams(gainModelCode(), params);
        var preparer = this.env(ModddelDataPreparer.class);
        preparer.checkIdAndTrim(define, params);
        autoEmbedVectorFieldsForUpdate(define, params, ids);
        preparer.validCheckForUpdate(define, params);
        preparer.setDefaultValueForUpdate(define, params);
        gainMultiQueryHandler().checkOne2OneExclusivity(define, params, false);

        Consumer<T> doUpdate = t -> {
            String auditBy = ThreadLocalTools.gainAuditBy();
            if (auditBy != null) {
                t.setUpdBy(auditBy);
            }
            if (ThreadLocalTools.getUserId() != null) {
                t.setUpdId(ThreadLocalTools.getUserId());
            }
            t.setUpdAt(LocalDateTime.now());
            int count = this.gainDbRepository().update(define, t);
            if (count <= 0) {
                throw new SystemException("修改异常,怀疑"+t.getId()+"不存在！");
            }
        };

        if (params.size() == 1) {
            doUpdate.accept(params.get(0));
        } else {
            Transaction.execute(i -> {
                for(var param : params) {
                    doUpdate.accept(param);
                }
            });
        }
        return ids;
    }

    /**
     * 当前实现不支持此方法，调用时将抛出 BusinessException。
     *
     * @param datas 待保存的记录列表。
     * @return 已保存记录的ID列表。
     * 在当前实现中，始终会抛出 BusinessException。
     */
    @Override
    public List<String> save(List<T> datas) {
        throw new BusinessException("db对象暂不支持保存操作");
    }

    /**
     * 根据ID从数据库中删除记录。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        // 检查写权限
        checkWritePermission(ids);

        IReadOnlyDefine define = this.gainModel();
        String updId = ThreadLocalTools.getUserId();
        String updBy = ThreadLocalTools.gainAuditByForDelete();
        this.gainDbRepository().delete(define, ids, updId, updBy);
    }

    @JsonIgnore
    protected static final PolishNotation idInIds = new PolishNotation("( id in '${ids}')", false);

    /**
     * 根据ID查询记录。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 匹配给定ID的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        if(Tools.isEmpty(ids)) {
            return new ArrayList<>();
        }
        IReadOnlyDefine define = this.gainModel();
        return this.select(idInIds.build(Map.of("ids", ids)), PolishConfig.all().fields(fields));
    }

    /**
     * 根据指定条件查询记录。
     *
     * @param param  指定条件。
     * @param config 查询配置。
     * @return 匹配指定条件的记录列表。
     */
    @Override
    public List<T> selectList(T param, PolishConfig config) {
        IReadOnlyDefine define = this.gainModel();

        PolishNotation notation = new PolishNotation();
        for (var f : define.getDefaultFields()) {
            var fieldObj = define.getFieldMap().get(f);
            var value = param.callGetter(fieldObj);
            if (value == null) {
                continue;
            }
            ValueType type = ValueType.INTEGER;
            if (value instanceof String) {
                type = ValueType.STRING;
            } else if (value instanceof java.time.LocalDateTime) {
                type = ValueType.STRING;
                value = ((java.time.LocalDateTime) value).truncatedTo(java.time.temporal.ChronoUnit.MILLIS).toString();
            }
            var node = new PolishNotation(new PolishExpression(f, JudgeSymbol.EQ, value, type));
            notation.addToSelfAnd(node);
        }

        return this.select(notation, config);
    }

    /**
     * 根据提供的波兰表示法和配置查询记录。
     *
     * @param polishNotation 用于查询的波兰表示法。
     * @param config         查询配置。
     * @return 匹配指定条件的记录列表。
     */
    @Override
    public List<T> select(PolishNotation polishNotation, PolishConfig config) {

        IReadOnlyDefine define = this.gainModel();

        polishNotation = applyDataFilter(polishNotation);
        polishNotation = resolveMultiQueryHandler(polishNotation).apply(polishNotation, define, "t");

        if (polishNotation.hasSimilarQuery()) {
            EmbeddingModel embeddingModel = envImpl(EmbeddingModel.class);
            polishNotation.embedding(embeddingModel::encode);
        }

        var fields = config.getFields();
        if (fields == null || fields.getDirectFieldList().isEmpty()) {
            fields = new PolishFields(define.getDefaultFields());
        }
        fields.resolve(define);
        env(ModddelDataLineRule.class).stripForbiddenFieldsFromFields(fields);

        List res = this.gainDbRepository().select(define, polishNotation, config);

        resolveMultiQueryHandler(polishNotation).loadIndirectFields(res, fields, define);

        // 列权限规则：内存裁剪查询结果字段
        env(ModddelDataColumnRule.class).stripColumnFieldsFromResults(gainModelCode(), res);

        return (List<T>) res.stream().map(m -> (T) m).collect(Collectors.toList());

    }

    private AbstractMultiQueryHandler multiQueryHandler;
    private AbstractMultiQueryHandler multiQueryV1Handler;

    protected AbstractMultiQueryHandler gainMultiQueryHandler() {
        if (multiQueryHandler == null) {
            multiQueryHandler = new MultiQueryV2Handler(this);
        }
        return multiQueryHandler;
    }

    private AbstractMultiQueryHandler resolveMultiQueryHandler(PolishNotation polishNotation) {
        if (polishNotation != null && hasNonDbCascade(polishNotation, this.gainModel())) {
            if (multiQueryV1Handler == null) {
                multiQueryV1Handler = new MultiQueryV1Handler(this);
            }
            return multiQueryV1Handler;
        }
        return gainMultiQueryHandler();
    }

    private boolean hasNonDbCascade(PolishNotation polishNotation, IReadOnlyDefine define) {
        boolean[] found = {false};
        polishNotation.forEachExpression(expr -> {
            if (found[0]) return;
            String field = expr.getField();
            if (field == null || !field.contains(".")) return;
            String[] parts = field.split("\\.");
            IReadOnlyDefine cur = define;
            for (int i = 0; i < parts.length - 1; i++) {
                var f = cur.getFieldMap().get(parts[i]);
                if (f == null) return;
                String refModel = f.getRefModel();
                if (refModel == null) return;
                IReadOnlyDefine refDefine = ModddelEnvironment.gainModel(refModel);
                if (refDefine == null) return;
                String storage = refDefine.getStorage();
                if (storage == null || !StorageType.valueOf(storage).hasDb()) {
                    found[0] = true;
                    return;
                }
                cur = refDefine;
            }
        });
        return found[0];
    }

    @Override
    public Long count(PolishNotation polishNotation) {
        IReadOnlyDefine define = this.gainModel();
        polishNotation = applyDataFilter(polishNotation);
        polishNotation = resolveMultiQueryHandler(polishNotation).apply(polishNotation, define, "t");
        return this.gainDbRepository().count(define, polishNotation);
    }

    /**
     * 新增时自动填充向量字段：遍历模型定义中的VectorField，
     * 如果有refKey指向的源字段且有值，则直接调用EmbeddingModel编码并设置向量值。
     */
    protected void autoEmbedVectorFieldsForInsert(IReadOnlyDefine define, List<T> datas) {
        if (datas == null || datas.isEmpty()) return;
        EmbeddingModel embeddingModel = envImpl(EmbeddingModel.class);

        for (var vectorFieldKey : define.getVectorFields()) {
            var field = define.getFieldMap().get(vectorFieldKey);
            String sourceFieldKey = field.getRefKey();
            if (Tools.isEmpty(sourceFieldKey)) continue;
            var sourceField = define.getFieldMap().get(sourceFieldKey);
            if (sourceField == null) continue;

            for (T data : datas) {
                Object sourceValue = data.callGetter(sourceField);
                if (sourceValue == null) continue;
                String vector = embeddingModel.encode(sourceValue.toString());
                data.callSetter(field, vector);
            }
        }
    }

    /**
     * 更新时按需填充向量字段：仅当入参传递了refKey源字段但未传递向量字段时，
     * 批量查询旧值进行比对，只在源值真正变化时才调用EmbeddingModel编码，以节省外部模型调用费用。
     */
    protected void autoEmbedVectorFieldsForUpdate(IReadOnlyDefine define, List<T> datas, List<String> ids) {
        if (datas == null || datas.isEmpty()) return;
        List<String> vectorFieldKeys = define.getVectorFields();
        if (Tools.isEmpty(vectorFieldKeys)) return;
        EmbeddingModel embeddingModel = envImpl(EmbeddingModel.class);

        Set<String> needQuerySourceFields = new LinkedHashSet<>();
        for (var vectorFieldKey : vectorFieldKeys) {
            var field = define.getFieldMap().get(vectorFieldKey);
            String sourceFieldKey = field.getRefKey();
            if (Tools.isEmpty(sourceFieldKey)) continue;
            var sourceField = define.getFieldMap().get(sourceFieldKey);
            if (sourceField == null) continue;

            boolean anyNeedCheck = false;
            for (T data : datas) {
                Object sourceValue = data.callGetter(sourceField);
                Object existingVector = data.callGetter(field);
                if (sourceValue != null && existingVector == null) {
                    anyNeedCheck = true;
                    break;
                }
            }
            if (anyNeedCheck) {
                needQuerySourceFields.add(sourceFieldKey);
            }
        }
        if (needQuerySourceFields.isEmpty()) return;

        String queryFields = String.join(",", needQuerySourceFields);
        List<T> oldDatas = this.selectByIds(ids, queryFields);
        Map<String, T> oldDataMap = new HashMap<>();
        for (T old : oldDatas) {
            oldDataMap.put(old.getId(), old);
        }

        for (var vectorFieldKey : vectorFieldKeys) {
            var field = define.getFieldMap().get(vectorFieldKey);
            String sourceFieldKey = field.getRefKey();
            if (Tools.isEmpty(sourceFieldKey)) continue;
            if (!needQuerySourceFields.contains(sourceFieldKey)) continue;
            var sourceField = define.getFieldMap().get(sourceFieldKey);
            if (sourceField == null) continue;

            for (T data : datas) {
                Object sourceValue = data.callGetter(sourceField);
                Object existingVector = data.callGetter(field);
                if (sourceValue == null || existingVector != null) continue;

                T oldData = oldDataMap.get(data.getId());
                if (oldData == null) {
                    String vector = embeddingModel.encode(sourceValue.toString());
                    data.callSetter(field, vector);
                    continue;
                }
                Object oldSourceValue = oldData.callGetter(sourceField);
                if (Objects.equals(sourceValue, oldSourceValue)) continue;

                String vector = embeddingModel.encode(sourceValue.toString());
                data.callSetter(field, vector);
            }
        }
    }

    /**
     * 如果模型对应的数据库结构不存在，则初始化数据库结构。
     * 检查模型的数据库表是否存在，如果不存在则经仓储 generateDDL（当前SQL方言）创建数据库表。
     * 如果表已存在，则检查字段一致性并输出警告。
     */
    public void initStructure() {
        env(DbStructure.class).initStructure(this.gainModel());
    }

    @Override
    public String loadMaxId() {
        return this.gainDbRepository().loadMaxId(this.gainModel());
    }
}
