package com.rofast.boot.repository;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.tools.InjectTools;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.*;

/**
 * 默认 SQL 方言实现：MySQL/MariaDB。
 * <br/>
 * 常规 CRUD、逻辑删除、树模型、结构自检在 MySQL 8+ 与 MariaDB 均可用；
 * 向量能力（VEC_FromText/VEC_ToText/VEC_DISTANCE、VECTOR INDEX）需 MariaDB 11.7+。
 * <br/>
 * 无状态值对象模型：不持有连接级状态，数据库产品名由仓储探测后作为 productName 参数传入。
 * 首次获取连接时仓储调用 {@link #validateProduct} 校验数据库产品，非 MySQL/MariaDB 直接 fail-fast，
 * 可通过 modddels.db.skip-product-check=true 跳过（不推荐）。
 * 适配其他数据库请实现 {@link ISqlDialect} 并注册为 @ValueObject 模型覆盖本实现。
 */
@Log4j2
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ValueObject(code = "modddel-sql-dialect-maria", name = "MariaDB/MySQL SQL方言")
public class MariaDialect extends ValueObjectModddel<MariaDialect> implements ISqlDialect {

    // ==================== SQL 方言片段 ====================

    @Override
    public String quote(String identifier) {
        return "`" + identifier + "`";
    }

    /**
     * MySQL/MariaDB 把反斜杠视为字符串内转义符，故需反斜杠翻倍 + 单引号翻倍。
     */
    @Override
    public String escapeValue(Object value) {
        if (value == null) {
            return "";
        }
        String str = Tools.toString(value);
        str = str.replace("\\", "\\\\");
        str = str.replace("'", "''");
        return str;
    }

    @Override
    public String findInSetExpr(String needle, String column) {
        return "FIND_IN_SET(" + needle + ", " + column + ") > 0";
    }

    @Override
    public String pageClause(int from, int size) {
        return "limit " + from + ", " + size;
    }

    @Override
    public String nowExpr(int precision) {
        return precision > 0 ? "NOW(" + precision + ")" : "NOW()";
    }

    @Override
    public String maxIdSql(String table) {
        return "select max(CAST(id AS SIGNED)) as maxId from " + table
                + " where CAST(id AS SIGNED) > 0";
    }

    @Override
    public String tableExistsSql(String table) {
        return "show tables like '" + escapeValue(table) + "';";
    }

    // ==================== 产品与向量能力 ====================

    /**
     * 向量能力仅 MariaDB 11.7+ 可用；productName 为 null（尚未探测）时按乐观路径放行。
     */
    @Override
    public boolean supportsVector(String productName) {
        return !isMysql(productName);
    }

    private static boolean isMysql(String productName) {
        if (productName == null) {
            return false;
        }
        var name = productName.toLowerCase();
        return name.contains("mysql") && !name.contains("maria");
    }

    private void checkVectorCapability(String productName) {
        if (isMysql(productName)) {
            throw new ConfigException("向量字段(VectorField)需要MariaDB 11.7+，当前数据库为MySQL。"
                    + "请移除模型中的向量字段或改用MariaDB。");
        }
    }

    @Override
    public String vectorInsertTemplate() {
        return "VEC_FromText(?)";
    }

    @Override
    public String vectorAssignTemplate() {
        return "VEC_FromText(?)";
    }

    @Override
    public String vectorSelectExpr(String columnRef) {
        return "VEC_ToText(" + columnRef + ")";
    }

    @Override
    public String vectorDistanceExpr(String columnRef) {
        return "VEC_DISTANCE(" + columnRef + ", VEC_FromText(?))";
    }

    @Override
    public void validateProduct(String productName) {
        if (productName == null) {
            return;
        }
        var name = productName.toLowerCase();
        if (name.contains("maria") || name.contains("mysql")) {
            return;
        }
        if ("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.db.skip-product-check"))) {
            log.warn("检测到非MySQL/MariaDB数据库({})，已按配置跳过产品校验，SQL方言可能不兼容", productName);
            return;
        }
        throw new ConfigException("默认SQL方言实现(MariaDialect)仅支持MySQL/MariaDB，检测到: " + productName
                + "。请实现ISqlDialect接口注册您的数据库方言模型，"
                + "或设置modddels.db.skip-product-check=true跳过检测(不推荐)。");
    }

    // ==================== DDL 生成 ====================

    @Override
    public String generateDDL(IReadOnlyDefine define, String productName) {
        StringBuilder ddl = new StringBuilder();
        var fields = new ArrayList<>(define.getFieldMap().values());
        fields.sort((a, b) -> a.getIndex() - b.getIndex());
        Set<String> uniqueRefKeys = new HashSet<>();
        Set<String> refKeys = new HashSet<>();
        for (var field : fields) {
            var fieldType = field.getFieldType();
            if (FieldType.Many2One.name().equals(fieldType)) {
                refKeys.add(InjectTools.sqlField(field.getRefKey()));
            }
            if (FieldType.One2One.name().equals(fieldType) && Boolean.TRUE.equals(field.getOwning())) {
                var refSqlKey = InjectTools.sqlField(field.getRefKey());
                uniqueRefKeys.add(refSqlKey);
            }
        }

        ddl.append("CREATE TABLE IF NOT EXISTS `").append(define.getTable()).append("` ( \n");
        ddl.append("    `id` VARCHAR(64) CHARACTER SET 'ascii' NOT NULL COMMENT 'ID',\n");
        for (var field : fields) {
            if (field.getSqlKey().equals(Modddel.ID)) {
                continue;
            }
            var columnDef = resolveColumnType(field, fields);
            if (columnDef == null) {
                continue;
            }
            if ("TEXT ".equals(columnDef)) {
                log.warn("字段 {}.{} 长度({})超过VARCHAR上限({})，已自动转为TEXT类型，索引将被跳过",
                        define.getTable(), field.getKey(), field.getLength(), ModddelField.TEXT);
            }
            ddl.append("    `").append(field.getSqlKey()).append("` ").append(columnDef);
            if ((FieldType.StringField.name().equals(field.getFieldType())
                    || FieldType.ListStrField.name().equals(field.getFieldType()))
                    && isIdLikeField(field)) {
                ddl.append(" CHARACTER SET 'ascii'");
            }
            if ("delAt".equals(field.getKey())) {
                // 逻辑删除哨兵：存活行固定为 NOT_DEL_TIME，联合唯一索引 (业务字段, del_at) 对存活行真正生效
                ddl.append(" NOT NULL DEFAULT '").append(Tools.NOT_DEL_STR).append("' ");
            } else {
                ddl.append(field.getNotEmpty() ? " NOT NULL" : " NULL ");
                if (Tools.eq(field.getUseDefault(), true) && !FieldType.TimeField.name().equals(field.getFieldType())) {
                    Object dv = field.getDefaultValue();
                    dv = dv instanceof Boolean ? ((Boolean) dv ? 1 : 0) : dv;
                    ddl.append(" DEFAULT '").append(escapeValue(dv)).append("' ");
                }
            }
            ddl.append(" COMMENT '").append(escapeValue(field.getName())).append("'");
            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                // VECTOR列不支持 COLLATE、DEFAULT 等子句
            } else if ((FieldType.StringField.name().equals(field.getFieldType())
                    || FieldType.ListStrField.name().equals(field.getFieldType()))
                    && !isIdLikeField(field)) {
                ddl.append(" COLLATE 'utf8mb4_general_ci'");
            }
            ddl.append(",\n");
        }
        ddl.append("  PRIMARY KEY (`id`) USING BTREE\n");
        boolean hasDelAt = define.getFieldMap().containsKey("delAt");
        for (var field : fields) {
            if (field.getSqlKey().equals(Modddel.ID)) {
                continue;
            }
            if (Boolean.TRUE.equals(field.getUnique())) {
                if (isTextField(field)) {
                    continue;
                }
                ddl.append("  , UNIQUE KEY `uk_").append(field.getSqlKey()).append("` (`")
                        .append(field.getSqlKey()).append("`");
                if (Boolean.TRUE.equals(define.getLogicDelete()) && hasDelAt) {
                    ddl.append(", `del_at`");
                }
                ddl.append(")\n");
            }
            if (Boolean.TRUE.equals(field.getDbIndex())) {
                if (isTextField(field)) {
                    continue;
                }
                ddl.append("  , KEY `idx_").append(field.getSqlKey()).append("` (`")
                        .append(field.getSqlKey()).append("`)\n");
            }
        }
        for (var refKey : refKeys) {
            if (uniqueRefKeys.contains(refKey)) {
                continue;
            }
            ddl.append("  , KEY `idx_").append(refKey).append("` (`")
                    .append(refKey).append("`)\n");
        }
        for (var field : fields) {
            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                checkVectorCapability(productName);
                String metric = field.getMetricType() != null ? field.getMetricType().toLowerCase() : "cosine";
                ddl.append("  , VECTOR INDEX `vidx_").append(field.getSqlKey())
                   .append("` (`").append(field.getSqlKey())
                   .append("`) DISTANCE=").append(metric).append("\n");
            }
        }
        ddl.append(") \n");
        ddl.append(" COMMENT= '").append(escapeValue(define.getModelName())).append("'\n");
        ddl.append(" COLLATE='utf8mb4_general_ci' \n");
        ddl.append(" ENGINE=InnoDB; \n");

        return ddl.toString();
    }

    public static String resolveColumnType(IReadOnlyField field, List<? extends IReadOnlyField> fields) {
        var fieldType = field.getFieldType();
        if (FieldType.TimeField.name().equals(fieldType)) {
            return "DATETIME(3) ";
        }
        if (FieldType.Many2One.name().equals(fieldType)) {
            return null;
        }
        if (FieldType.One2One.name().equals(fieldType) && Boolean.TRUE.equals(field.getOwning())) {
            return null;
        }
        if (FieldType.StringField.name().equals(fieldType)) {
            return field.getLength() >= ModddelField.TEXT ? "TEXT " : "VARCHAR(" + field.getLength() + ") ";
        }
        if (FieldType.LongField.name().equals(fieldType)) {
            return "BIGINT(19) ";
        }
        if (FieldType.IntegerField.name().equals(fieldType)) {
            return "INT(11) ";
        }
        if (FieldType.DoubleField.name().equals(fieldType)) {
            return "DOUBLE ";
        }
        if (FieldType.CurrencyField.name().equals(fieldType)) {
            return "DECIMAL(20," + field.getLength() + ") ";
        }
        if (FieldType.BooleanField.name().equals(fieldType)) {
            return "TINYINT(1) ";
        }
        if (FieldType.ListStrField.name().equals(fieldType)) {
            return field.getLength() >= ModddelField.TEXT ? "TEXT " : "VARCHAR(" + field.getLength() + ") ";
        }
        if (FieldType.VectorField.name().equals(field.getFieldType())) {
            return "VECTOR(" + field.getLength() + ") ";
        }
        return null;
    }

    private static boolean isTextField(IReadOnlyField field) {
        return (FieldType.StringField.name().equals(field.getFieldType())
                || FieldType.ListStrField.name().equals(field.getFieldType()))
                && field.getLength() != null
                && field.getLength() >= ModddelField.TEXT;
    }

    private static boolean isIdLikeField(IReadOnlyField field) {
        var key = field.getKey();
        return "id".equals(key) || key.endsWith("Id");
    }

    // ==================== 结构自检 ====================

    @Override
    public List<String> checkStructure(IReadOnlyDefine define) {
        var jdbcTemplate = SpringUtils.getBean(JdbcTemplate.class);
        var table = define.getTable();
        var sql = "SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT, COLUMN_COMMENT " +
                "FROM INFORMATION_SCHEMA.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" +
                escapeValue(table) + "' " +
                "ORDER BY ORDINAL_POSITION";
        var rows = jdbcTemplate.queryForList(sql);

        var actualColumns = new LinkedHashMap<String, Map<String, Object>>();
        for (var row : rows) {
            actualColumns.put(
                    ((String) row.get("COLUMN_NAME")).toLowerCase(),
                    row
            );
        }

        var existingIndexes = getExistingIndexes(jdbcTemplate, table);

        var fields = new ArrayList<>(define.getFieldMap().values());
        fields.sort(Comparator.comparingInt(IReadOnlyField::getIndex));

        var diffs = new ArrayList<String>();

        for (var field : fields) {
            var sqlKey = field.getSqlKey();
            var colName = sqlKey.toLowerCase();
            if (colName.equals("id")) {
                continue;
            }
            var columnType = resolveColumnType(field, fields);
            if (columnType == null) {
                continue;
            }
            var actual = actualColumns.get(colName);
            if (actual == null) {
                diffs.add("缺少列: " + colName);
                diffs.add("  期望: " + buildColumnDef(field, columnType));
                diffs.add("  建议: ALTER TABLE `" + table + "` ADD COLUMN " + buildColumnDef(field, columnType) + ";");
                if (FieldType.VectorField.name().equals(field.getFieldType())) {
                    diffs.add("  建议: " + buildVectorIndexDdl(table, field) + ";");
                }
                continue;
            }
            var expectedType = columnType.toLowerCase().trim();
            var actualType = ((String) actual.get("COLUMN_TYPE")).toLowerCase();
            // delAt 为逻辑删除哨兵列，DDL 特判为 NOT NULL DEFAULT NOT_DEL_TIME，不跟随 notEmpty 配置
            var expectedNullable = "delAt".equals(field.getKey()) ? false : !Boolean.TRUE.equals(field.getNotEmpty());
            var actualNullable = "YES".equalsIgnoreCase((String) actual.get("IS_NULLABLE"));
            // 时间字段不支持默认值，跳过默认值比较
            var isTimeField = FieldType.TimeField.name().equals(field.getFieldType());
            var expectedDefault = isTimeField ? null : resolveExpectedDefault(field);
            var actualDefault = isTimeField ? null : parseActualDefault(actual.get("COLUMN_DEFAULT"));
            var expectedComment = field.getName();
            var actualComment = actual.get("COLUMN_COMMENT") == null ? "" : actual.get("COLUMN_COMMENT").toString();

            var hasDiff = !actualType.equals(expectedType)
                    || expectedNullable != actualNullable
                    || !Objects.equals(expectedDefault, actualDefault)
                    || !expectedComment.equals(actualComment);

            if (hasDiff) {
                var actualDef = buildActualColumnDef(actual);
                var expectedDef = buildColumnDef(field, columnType);
                diffs.add("列 " + colName + " 定义不一致");
                diffs.add("  实际: " + actualDef);
                diffs.add("  期望: " + expectedDef);
                diffs.add("  建议: ALTER TABLE `" + table + "` MODIFY COLUMN " + expectedDef + ";");
            }

            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                var indexName = "vidx_" + colName;
                if (!existingIndexes.contains(indexName)) {
                    diffs.add("缺少向量索引: " + indexName);
                    diffs.add("  建议: " + buildVectorIndexDdl(table, field) + ";");
                }
            }
        }

        for (var colName : actualColumns.keySet()) {
            if (!colName.equals("id") && !isExpectedColumn(colName, fields)) {
                var actual = actualColumns.get(colName);
                diffs.add("多余列: " + colName);
                diffs.add("  实际: " + buildActualColumnDef(actual));
                diffs.add("  建议: ALTER TABLE `" + table + "` DROP COLUMN `" + colName + "`;");
            }
        }

        return diffs;
    }

    private String buildActualColumnDef(Map<String, Object> actual) {
        var sb = new StringBuilder();
        sb.append("`").append(actual.get("COLUMN_NAME")).append("` ");
        sb.append(((String) actual.get("COLUMN_TYPE")).toUpperCase());
        sb.append("YES".equalsIgnoreCase((String) actual.get("IS_NULLABLE")) ? " NULL" : " NOT NULL");
        var actualDefault = parseActualDefault(actual.get("COLUMN_DEFAULT"));
        if (actualDefault != null) {
            sb.append(" DEFAULT '").append(actualDefault).append("'");
        }
        var comment = actual.get("COLUMN_COMMENT");
        if (comment != null && !comment.toString().isEmpty()) {
            sb.append(" COMMENT '").append(comment).append("'");
        }
        return sb.toString();
    }

    private String parseActualDefault(Object rawDefault) {
        if (rawDefault == null) {
            return null;
        }
        var value = rawDefault.toString();
        if ("NULL".equals(value)) {
            return null;
        }
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            value = value.substring(1, value.length() - 1);
        }
        return value;
    }

    private String resolveExpectedDefault(IReadOnlyField field) {
        if (!Boolean.TRUE.equals(field.getUseDefault())) {
            return null;
        }
        Object dv = field.getDefaultValue();
        if (dv == null) {
            return null;
        }
        // 字符串 "NULL" 与数据库的 DEFAULT NULL 等价，不应视为差异
        if (dv instanceof String && "NULL".equalsIgnoreCase((String) dv)) {
            return null;
        }
        dv = dv instanceof Boolean ? ((Boolean) dv ? 1 : 0) : dv;
        return escapeValue(dv);
    }

    private String buildColumnDef(IReadOnlyField field, String columnType) {
        var sb = new StringBuilder();
        sb.append("`").append(field.getSqlKey()).append("` ").append(columnType.trim().toUpperCase());
        if ("delAt".equals(field.getKey())) {
            sb.append(" NOT NULL DEFAULT '").append(Tools.NOT_DEL_STR).append("'");
        } else {
            sb.append(Boolean.TRUE.equals(field.getNotEmpty()) ? " NOT NULL" : " NULL");
            if (Boolean.TRUE.equals(field.getUseDefault()) && !FieldType.TimeField.name().equals(field.getFieldType())) {
                Object dv = field.getDefaultValue();
                dv = dv instanceof Boolean ? ((Boolean) dv ? 1 : 0) : dv;
                sb.append(" DEFAULT '").append(escapeValue(dv)).append("'");
            }
        }
        sb.append(" COMMENT '").append(escapeValue(field.getName())).append("'");
        return sb.toString();
    }

    private boolean isExpectedColumn(String colName, List<? extends IReadOnlyField> fields) {
        for (var f : fields) {
            if (f.getSqlKey().toLowerCase().equals(colName)) {
                return true;
            }
        }
        return false;
    }

    private Set<String> getExistingIndexes(JdbcTemplate jdbcTemplate, String table) {
        var indexes = new HashSet<String>();
        try {
            var sql = "SELECT INDEX_NAME FROM INFORMATION_SCHEMA.STATISTICS " +
                    "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = '" +
                    escapeValue(table) + "'";
            var rows = jdbcTemplate.queryForList(sql);
            for (var row : rows) {
                indexes.add(((String) row.get("INDEX_NAME")).toLowerCase());
            }
        } catch (Exception e) {
            log.warn("查询索引信息失败: {}", e.getMessage());
        }
        return indexes;
    }

    private String buildVectorIndexDdl(String table, IReadOnlyField field) {
        String metric = field.getMetricType() != null ? field.getMetricType().toLowerCase() : "cosine";
        return "ALTER TABLE `" + table + "` ADD VECTOR INDEX `vidx_" + field.getSqlKey()
                + "` (`" + field.getSqlKey() + "`) DISTANCE=" + metric;
    }
}