package com.rofast.boot.repository;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import lombok.extern.log4j.Log4j2;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.IdSource;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 默认数据库仓储实现：承载全部方言无关的流程控制
 * （字段过滤、逻辑删除哨兵、_setNull 处理、参数装配顺序、向量参数顺序等），
 * SQL 文本差异全部委托 {@link ISqlDialect}（经 {@link SqlDialectResolver} 解析当前方言）。
 * <br/>
 * 首次获取连接时探测数据库产品名并交由方言校验，非匹配数据库直接 fail-fast。
 * 适配其他数据库请实现 {@link ISqlDialect} 注册方言模型，无需替换本仓储。
 */
@Log4j2
@Component
@SuppressWarnings({"rawtypes", "unchecked"})
public class DefaultDbRepository implements DbRepository {

    private JdbcTemplate lazyJdbcTemplate;

    /**
     * 首次连接时探测的数据库产品名，null=尚未探测（如静态DDL门面场景）。
     * 连接生命周期归仓储持有，方言无状态，产品名以参数传入。
     */
    private String productName;

    private ISqlDialect dialect() {
        return SqlDialectResolver.dialect();
    }

    /**
     * 向量能力守卫：方言不支持时提前 fail-fast，避免拼出非法 SQL。
     */
    private void checkVector() {
        if (!dialect().supportsVector(productName)) {
            throw new ConfigException("当前SQL方言不支持向量字段(VectorField)，请选择支持向量的数据库方言或移除模型中的向量字段");
        }
    }

    // ==================== 基础设施 ====================

    @Override
    public JdbcTemplate getJdbcTemplate() {
        if (lazyJdbcTemplate == null) {
            var template = SpringUtils.getBean(JdbcTemplate.class);
            if (template != null) {
                checkDatabaseProduct(template);
            }
            lazyJdbcTemplate = template;
        }
        return lazyJdbcTemplate;
    }

    private void checkDatabaseProduct(JdbcTemplate template) {
        try {
            var dataSource = template.getDataSource();
            if (dataSource == null) {
                return;
            }
            try (var conn = dataSource.getConnection()) {
                productName = conn.getMetaData().getDatabaseProductName();
                dialect().validateProduct(productName);
            }
        } catch (ConfigException e) {
            throw e;
        } catch (Exception e) {
            log.warn("数据库产品检测失败(跳过): {}", e.getMessage());
        }
    }

    @Override
    public List<Map<String, Object>> query(String sql, Object... params) {
        log.info("通用查询: {}", sql);
        log.info("查询参数: {}", Arrays.toString(params));
        var res = getJdbcTemplate().queryForList(sql, params);
        log.info("查询结果: {}条", res.size());
        return res;
    }

    @Override
    public int exeDML(String sql, Object... params) {
        String trimmed = sql.trim().toUpperCase();
        if (trimmed.startsWith("CREATE") || trimmed.startsWith("ALTER")
                || trimmed.startsWith("DROP") || trimmed.startsWith("TRUNCATE")) {
            throw new ConfigException(
                    "exeDML不允许执行DDL语句，DDL仅在初始化表结构时开放。SQL: " + sql);
        }
        log.info("执行DML: {}", sql);
        log.info("DML参数: {}", Arrays.toString(params));
        var count = getJdbcTemplate().update(sql, params);
        log.info("DML结果: {}", count);
        return count;
    }

    // ==================== CRUD ====================

    @Override
    public int restoreLogicallyDeleted(IReadOnlyDefine define, String id) {
        var dialect = dialect();
        String sql = "update " + dialect.quote(define.getTable()) + " set " + dialect.quote("del_at") + " = '"
                + Tools.NOT_DEL_STR + "' where " + dialect.quote("id") + " = ?";
        log.info("恢复逻辑删除记录: table={}, id={}", define.getTable(), id);
        return getJdbcTemplate().update(sql, id);
    }

    @Override
    public int insert(IReadOnlyDefine define, List<? extends Modddel> models) {
        var dialect = dialect();

        StringBuilder insertSql = new StringBuilder("insert into ").append(dialect.quote(define.getTable()));

        StringBuilder fieldsSql = new StringBuilder(" ( ");
        List<Object> allParams = new ArrayList<>();
        StringBuilder valuesTemplate = new StringBuilder();

        String more = "";
        var fields = new ArrayList<>(define.getFieldMap().values());
        fields.sort(Comparator.comparingInt(IReadOnlyField::getIndex));
        List<IReadOnlyField> effectiveFields = new ArrayList<>();
        for (int j = 0; j < fields.size(); j++) {
            IReadOnlyField field = fields.get(j);
            if (Tools.eq(field.getFieldType(), FieldType.ListField, FieldType.One2Many
                    , FieldType.Many2One, FieldType.One2One, FieldType.Many2Many)) {
                continue;
            }
            if(Tools.eq(field.getKey(), "updBy", "updId", "updAt", "delAt")) {
                continue;
            }
            effectiveFields.add(field);
            fieldsSql.append(more).append(dialect.quote(field.getSqlKey()));
            if (more.isEmpty()) {
                more = " , ";
            }
        }
        fieldsSql.append(")");

        for (int i = 0; i < models.size(); i++) {
            var model = models.get(i);
            if (i > 0) {
                valuesTemplate.append(", ");
            }
            valuesTemplate.append("(");
            for (int j = 0; j < effectiveFields.size(); j++) {
                IReadOnlyField field = effectiveFields.get(j);
                if (j > 0) {
                    valuesTemplate.append(", ");
                }
                var value = model.callGetter(field.getKey());
                if (value == null) {
                    valuesTemplate.append("null");
                } else if (FieldType.VectorField.name().equals(field.getFieldType())) {
                    checkVector();
                    valuesTemplate.append(dialect.vectorInsertTemplate());
                    allParams.add(value);  // String 值，如 "[0.1, 0.2, ...]"
                } else if (FieldType.ListStrField.name().equals(field.getFieldType())) {
                    valuesTemplate.append("?");
                    allParams.add(String.join(",", (List<String>) value));
                } else {
                    valuesTemplate.append("?");
                    if (FieldType.TimeField.name().equals(field.getFieldType())) {
                        allParams.add(((LocalDateTime) value).truncatedTo(ChronoUnit.MILLIS));
                    } else {
                        allParams.add(value);
                    }
                }
            }
            valuesTemplate.append(")");
        }

        insertSql.append(fieldsSql);
        insertSql.append("\nvalues ").append(valuesTemplate);
        insertSql.append(";");

        var sql = insertSql.toString();
        log.info("执行插入\nsql:{}", sql);
        log.info("插入参数: {}", Arrays.toString(allParams.toArray()));
        var count = getJdbcTemplate().update(sql, allParams.toArray());
        log.info("插入统计: "+ count);
        return count;
    }


    @Override
    public int update(IReadOnlyDefine define, Modddel model) {
        var dialect = dialect();

        String id = model.getId();
        if (Tools.isEmpty(id)) {
            throw new ParamDisallowedException("update操作必须传递ID, 模型:" + define.getModelCode());
        }

        StringBuilder updateSql = new StringBuilder(" update ").append(dialect.quote(define.getTable())).append(" set ");
        List<Object> params = new ArrayList<>();

        String more = "";
        var fields = new ArrayList<>(define.getFieldMap().values());
        fields.sort(Comparator.comparingInt(IReadOnlyField::getIndex));
        for (int j = 0; j < fields.size(); j++) {
            IReadOnlyField field = fields.get(j);
            if (Boolean.TRUE.equals(field.getNeverUpdate())) {
                continue;
            }
            var value = model.callGetter(field.getKey());
            if (value == null) {
                continue;
            }
            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                checkVector();
                updateSql.append(more).append(dialect.quote(field.getSqlKey())).append(" = ").append(dialect.vectorAssignTemplate());
            } else {
                updateSql.append(more).append(dialect.quote(field.getSqlKey())).append(" = ?");
            }

            if (FieldType.ListStrField.name().equals(field.getFieldType())) {
                params.add(String.join(",", (List<String>) value));
            } else if (FieldType.TimeField.name().equals(field.getFieldType())) {
                params.add(((LocalDateTime) value).truncatedTo(ChronoUnit.MILLIS));
            } else {
                params.add(value);
            }

            if (more.isEmpty()) {
                more = " , ";
            }
        }

        if (!Tools.isEmpty(model.get_setNull())) {
            for (var setNull : model.get_setNull()) {
                var f = define.getFieldMap().get((String) setNull);
                if (f == null) {
                    throw new ParamDisallowedException("您要设空的字段,模型库中不存在!" + setNull);
                }
                if(Boolean.TRUE.equals(f.getNotEmpty())) {
                    continue;
                }
                updateSql.append(" , ").append(dialect.quote(f.getSqlKey())).append(" = null");
            }
        }

        if (more.isEmpty() && Tools.isEmpty(model.get_setNull())) {
            log.warn("update操作无有效更新字段, 模型:{}, id:{}, 跳过执行", define.getModelCode(), id);
            return 0;
        }

        updateSql.append(" where ").append(Modddel.ID).append(" = ?");
        params.add(id);
        if (Boolean.TRUE.equals(define.getLogicDelete())) {
            updateSql.append(" and ").append(dialect.quote("del_at")).append(" = '").append(Tools.NOT_DEL_STR).append("' ");
        }

        var sql = updateSql.toString();
        log.info("执行更新\nsql:{}", sql);
        log.info("更新参数: {}", Arrays.toString(params.toArray()));
        var count = getJdbcTemplate().update(sql, params.toArray());
        log.info("更新结果: {}", count);
        return count;
    }


    @Override
    public int delete(IReadOnlyDefine define, List<String> ids, String updId, String updBy) {
        var dialect = dialect();
        if (Tools.isEmpty(ids)) {
            return 0;
        }
        for (int i = 0; i < ids.size(); i++) {
            if (Tools.isEmpty(ids.get(i))) {
                throw new ParamDisallowedException(
                        "delete操作ID列表中存在空值, 模型:" + define.getModelCode() + ", 下标:" + i);
            }
        }
        StringBuilder sb = new StringBuilder();
        List<Object> params = new ArrayList<>();
        if (define.getLogicDelete()) {
            sb.append(" update ").append(dialect.quote(define.getTable()))
                    .append(" set upd_at = ").append(dialect.nowExpr(0));
            if (updId != null) {
                sb.append(", upd_id = ?");
                params.add(updId);
            }
            if (updBy != null) {
                sb.append(", upd_by = ?");
                params.add(updBy);
            }
            sb.append(", ").append(dialect.quote("del_at")).append(" = ").append(dialect.nowExpr(3));
            if (Tools.eq(define.getIdFrom(), IdSource.EXTERNAL.name())) {
                sb.append(", ").append(dialect.quote("id")).append(" = CASE ").append(dialect.quote("id"));
                for (String id : ids) {
                    sb.append(" WHEN ? THEN ?");
                    params.add(id);
                    params.add(rewriteDeletedId(id));
                }
                sb.append(" END");
            }
            sb.append(" where ").append(Modddel.ID).append(" in ( ");
        } else {
            sb.append(" delete from ").append(dialect.quote(define.getTable()))
                    .append(" where ").append(Modddel.ID).append(" in ( ");
        }
        sb.append("?");
        params.add(ids.get(0));
        for (int i = 1; i < ids.size(); i++) {
            sb.append(", ?");
            params.add(ids.get(i));
        }
        sb.append(")");
        var sql = sb.toString();
        log.info("执行删除\nsql:{}", sql);
        log.info("删除参数: {}", Arrays.toString(params.toArray()));
        var deleteCount = getJdbcTemplate().update(sql, params.toArray());
        log.info("deleteCount: {}", deleteCount);
        return deleteCount;
    }

    private String rewriteDeletedId(String id) {
        String ts = String.valueOf(System.currentTimeMillis());
        String combined = id + "_" + ts;
        if (combined.length() <= 64) {
            return combined;
        }
        int tsMaxLen = 64 - id.length() - 1;
        return id + "_" + ts.substring(ts.length() - tsMaxLen);
    }

    private String sqlSelectFields(IReadOnlyDefine define, List<String> fields) {
        var dialect = dialect();
        if (fields.isEmpty()) {
            throw new ConfigException(
                    "您没有设置查询任何字段? 或者您要查询的模型没有任何字段?" + define.getModelCode()
            );
        }
        //ID必查,所以先把ID丢上去
        StringBuilder sqlFields = new StringBuilder("t.").append(dialect.quote("id"));
        for (int i = 0; i < fields.size(); i++) {
            String fieldKey = fields.get(i);
            if (Tools.eq(fieldKey, Modddel.ID)) {
                //ID加过了,这里跳过
                continue;
            }
            IReadOnlyField field = define.getFieldMap().get(fieldKey);
            if (field == null) {
                throw new ParamDisallowedException(
                        "您想要查询的字段,在模型中不存在?model:" + define.getModelCode() + ",key:" + fields.get(i) +
                                ", 有效字段请查看模型配置"
                );
            }
            if (Tools.eq(field.getFieldType(), FieldType.ListField)) {
                throw new ParamDisallowedException(
                        "DbModddel不支持List类型字段?,请检查您的模型!" + define.getModelCode()
                );
            }
            if (Tools.eq(field.getFieldType(), FieldType.ObjectField)) {
                throw new ParamDisallowedException(
                        "DbModddel不支持Object类型字段?,请检查您的模型!" + define.getModelCode()
                );
            }
            if (Tools.eq(field.getFieldType(), FieldType.One2Many)) {
                //关系型字段丢在模型层处理,这里跳过
                continue;
            }
            if (Tools.eq(field.getFieldType(), FieldType.Many2Many)) {
                continue;
            }
            if (Tools.eq(field.getFieldType(), FieldType.Many2One)) {
                if (fields.contains(field.getRefKey())) {
                    continue;
                }
                field = define.getFieldMap().get(field.getRefKey());
                if (field == null) {
                    throw new ParamDisallowedException(
                            "您字段上配置的外键,在当前模型不存在, field:" + fieldKey + ",modelCode:" +
                                    define.getModelCode() + " 有效字段请查看模型配置"
                    );
                }
            }
            if (FieldType.One2One.name().equals(field.getFieldType())) {
                if (Boolean.TRUE.equals(field.getOwning())) {
                    if (fields.contains(field.getRefKey())) {
                        continue;
                    }
                    field = define.getFieldMap().get(field.getRefKey());
                    if (field == null) {
                        throw new ParamDisallowedException(
                                "One2One字段配置的外键在当前模型不存在, field:" + fieldKey + ",modelCode:" +
                                        define.getModelCode()
                        );
                    }
                } else {
                    continue;
                }
            }
            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                checkVector();
                String colRef = "t." + dialect.quote(field.getSqlKey());
                sqlFields.append(",").append(dialect.vectorSelectExpr(colRef)).append(" AS ").append(dialect.quote(field.getSqlKey()));
            } else {
                sqlFields.append(",t.").append(dialect.quote(field.getSqlKey()));
            }
        }
        return sqlFields.toString();
    }


    @Override
    public List<? extends Modddel> select(IReadOnlyDefine define, PolishNotation polish, PolishConfig config) {
        var dialect = dialect();

        polish = polish == null ? new PolishNotation() : polish;
        var from = config.getFrom();
        var size = config.getSize();
        var fields = config.getFields() == null ? define.getDefaultFields() : config.getFields().getDirectFieldList();

        String sqlFields = sqlSelectFields(define, fields);

        // ---- 向量搜索处理 ----
        List<Object> vecParams = new ArrayList<>();
        String distanceSql = buildDistanceSql(define, polish, vecParams);

        StringBuilder sb = new StringBuilder("\nselect ").append(sqlFields);
        if (distanceSql != null) {
            sb.append(", ").append(distanceSql);
        }
        sb.append("\nfrom ").append(dialect.quote(define.getTable())).append(" t ");

        var whereResult = PolishSqlCompiler.compile(polish);
        sb.append(" \nwhere ").append(whereResult.getSql());
        if (Boolean.TRUE.equals(define.getLogicDelete())) {
            var contains = polish.containsField("delAt");
            if (!contains) {
                sb.append(" AND t.").append(dialect.quote("del_at")).append(" = '").append(Tools.NOT_DEL_STR).append("' ");
            }
        }
        if (distanceSql != null) {
            sb.append(" \norder by ").append(dialect.quote("_similarity")).append(" asc ");
        } else {
            sb.append(" \norder by ").append(buildSortSql(define, config));
        }
        sb.append(" \n").append(dialect.pageClause(from, size));

        // 合并参数：vecParams 在前，where 参数在后
        List<Object> allParams = new ArrayList<>();
        allParams.addAll(vecParams);
        allParams.addAll(Arrays.asList(whereResult.getParamsArray()));

        String sql = sb.toString();
        log.info("执行查询sql:\n{}", sql);
        log.info("查询参数: {}", Arrays.toString(allParams.toArray()));
        List<Map<String, Object>> list = getJdbcTemplate().queryForList(sql, allParams.toArray());
        log.info("结果:{}条", list.size());
        return Convertor.dbToModddelList(define.getModelCode(), list);

    }

    private String buildDistanceSql(IReadOnlyDefine define, PolishNotation polish, List<Object> vecParams) {
        if (!polish.hasSimilarQuery()) return null;
        checkVector();
        var dialect = dialect();
        var similarQueries = polish.getSimilarQueries();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < similarQueries.size(); i++) {
            var sq = similarQueries.get(i);
            IReadOnlyField vectorField = findVectorField(define, sq.getSourceField());
            if (i > 0) sb.append(" + ");
            sb.append(sq.getWeight()).append(" * ")
              .append(dialect.vectorDistanceExpr("t." + dialect.quote(vectorField.getSqlKey())));
            vecParams.add(sq.getVectorString());
        }
        sb.append(" AS ").append(dialect.quote("_similarity"));
        return sb.toString();
    }

    private IReadOnlyField findVectorField(IReadOnlyDefine define, String fieldKey) {
        IReadOnlyField field = define.getFieldMap().get(fieldKey);
        if (field != null && FieldType.VectorField.name().equals(field.getFieldType())) {
            return field;
        }
        for (var f : define.getFieldMap().values()) {
            if (FieldType.VectorField.name().equals(f.getFieldType())
                    && fieldKey.equals(f.getRefKey())) {
                return f;
            }
        }
        throw new RuntimeException("找不到字段 [" + fieldKey + "] 对应的向量字段");
    }

    private String buildSortSql(IReadOnlyDefine define, PolishConfig config) {
        var dialect = dialect();
        var sorts = config.getSorts();
        if (sorts != null && !sorts.isEmpty()) {
            var sb = new StringBuilder();
            for (int i = 0; i < sorts.size(); i++) {
                var entry = sorts.get(i);
                var field = define.getFieldMap().get(entry.getKey());
                if (field == null) {
                    continue;
                }
                if (!sb.isEmpty()) {
                    sb.append(", ");
                }
                sb.append("t.").append(dialect.quote(field.getSqlKey()));
                sb.append(Boolean.TRUE.equals(entry.getValue()) ? " desc" : " asc");
            }
            if (!sb.isEmpty()) {
                return sb.toString();
            }
        }
        return define.getSort();
    }


    @Override
    public Long count(IReadOnlyDefine define, PolishNotation polish) {
        var dialect = dialect();

        StringBuilder sb = new StringBuilder(" select count(1) as num")
                .append("\nfrom ").append(dialect.quote(define.getTable())).append(" t ");
        var whereResult = PolishSqlCompiler.compile(polish);

        sb.append("\nwhere ").append(whereResult.getSql());
        if (Boolean.TRUE.equals(define.getLogicDelete())) {
            var contains = polish.containsField("delAt");
            if (!contains) {
                sb.append(" AND t.").append(dialect.quote("del_at")).append(" = '").append(Tools.NOT_DEL_STR).append("' ");
            }
        }
        String sql = sb.toString();
        log.info("执行统计\nsql:{}", sql);
        log.info("统计参数: {}", Arrays.toString(whereResult.getParamsArray()));
        var count = getJdbcTemplate().queryForObject(sql, Long.class, whereResult.getParamsArray());
        log.info("统计结果：{}", count);
        return count;
    }

    // ==================== 结构与 ID ====================

    @Override
    public String generateDDL(IReadOnlyDefine define) {
        return dialect().generateDDL(define, productName);
    }

    @Override
    public boolean tableExists(String table) {
        var res = getJdbcTemplate().queryForList(dialect().tableExistsSql(table));
        return !res.isEmpty();
    }

    @Override
    public List<String> checkStructure(IReadOnlyDefine define) {
        return dialect().checkStructure(define);
    }

    @Override
    public String loadMaxId(IReadOnlyDefine define) {
        var result = this.query(dialect().maxIdSql(define.getTable()));
        if (result.isEmpty() || result.get(0).get("maxId") == null) {
            return "0";
        }
        return result.get(0).get("maxId").toString();
    }

    // ==================== 树模型维护 ====================

    @Override
    public int updateTreeParent(String table, String parentId, String path, String id) {
        var tableSql = dialect().quote(table);
        if (Tools.isEmpty(parentId)) {
            var dml = "update " + tableSql + " set parent_id = null, path = ? where id = ?";
            return exeDML(dml, path, id);
        }
        var dml = "update " + tableSql + " set parent_id = ?, path = ? where id = ?";
        return exeDML(dml, parentId, path, id);
    }

    @Override
    public int cascadeTreePath(String table, String oldPathPrefix, String newPathPrefix) {
        // 使用 SQL 的 replace 函数批量更新子节点的 path
        var dml = "update " + dialect().quote(table) + " set path = replace(path, ?, ?) where path like ?";
        return exeDML(dml, oldPathPrefix, newPathPrefix, oldPathPrefix + ",%");
    }

    @Override
    public List<String> selectTreeDescendantIds(IReadOnlyDefine define, String id) {
        var dialect = dialect();
        var sql = "select id from " + dialect.quote(define.getTable())
                + " where " + dialect.findInSetExpr("?", dialect.quote("path"))
                + " and " + dialect.quote("del_at") + " = '" + Tools.NOT_DEL_STR + "'";
        var rows = query(sql, id);
        return rows.stream().map(r -> Tools.toString(r.get(Modddel.ID))).toList();
    }

    @Override
    public List<Map<String, Object>> selectTreeNodesByPath(IReadOnlyDefine define, String fieldsSql, String pathCsv) {
        var dialect = dialect();
        var sql = "select " + fieldsSql + " from " + dialect.quote(define.getTable())
                + " where " + dialect.findInSetExpr(dialect.quote("id"), "?")
                + " and " + dialect.quote("del_at") + " = '" + Tools.NOT_DEL_STR + "'";
        return query(sql, pathCsv);
    }

    @Override
    public List<Map<String, Object>> selectTreeDescendants(IReadOnlyDefine define, String fieldsSql, String id) {
        var dialect = dialect();
        var sql = "select " + fieldsSql + " from " + dialect.quote(define.getTable())
                + " where " + dialect.findInSetExpr("?", dialect.quote("path"))
                + " and " + dialect.quote("del_at") + " = '" + Tools.NOT_DEL_STR + "'";
        return query(sql, id);
    }
}