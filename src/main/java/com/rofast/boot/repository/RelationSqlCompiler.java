package com.rofast.boot.repository;

import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.repository.support.SqlBuildResult;
import com.rofast.boot.tools.InjectTools;

import java.util.Arrays;
import java.util.List;

/**
 * 关系级联 SQL 编译器：把关系链的逐级条件编译为 EXISTS / IN 子查询与 relationNull 改写片段。
 * <br/>
 * 编译产物是标准 SQL（EXISTS/IN/IS NULL 各库通用），不属于方言；仅标识符引号经 {@link ISqlDialect} 产出。
 * 由 MultiQueryV2Handler 在完成关系链解析与数据规则递归后逐级调用，SQL 文本统一收编在本类。
 * <br/>
 * 参数顺序约定：规则 SQL 文本拼在内层条件之前，规则参数相应插入在内层参数之前（{@link #prependParams}）。
 */
public class RelationSqlCompiler {

    /**
     * 关系链尾节点条件：alias.字段 操作符 参数化值 [AND 数据规则]。
     * 值编译复用 {@link PolishSqlCompiler#appendValue}，参数追加到 params 尾部。
     */
    public static String tailCondition(String alias, String selfField, PolishExpression expr,
                                       List<Object> params, String ruleRawSql, Object[] ruleParams) {
        var dialect = SqlDialectResolver.dialect();
        var result = new SqlBuildResult();
        result.appendSql(alias + "." + dialect.quote(selfField) + JudgeSymbol.sqlSymbol(expr.getOperator()));
        PolishSqlCompiler.appendValue(result, expr.getOperator(), expr.getValue(), expr.getValueType());
        if (ruleRawSql != null) {
            result.appendSql(" AND " + ruleRawSql);
            if (ruleParams != null) {
                for (Object p : ruleParams) {
                    result.addParam(p);
                }
            }
        }
        params.addAll(result.getParams());
        return result.getSql();
    }

    /**
     * EXISTS 级（One2Many / 非 owning One2One）：外层 id 关联内层 refKey 的存在性子查询。
     */
    public static String existsLevel(String innerAlias, String innerTable, String innerOutField,
                                     String outerAlias, String outerSelfField, String innerRawSql,
                                     List<Object> params, String ruleRawSql, Object[] ruleParams) {
        var dialect = SqlDialectResolver.dialect();
        var sb = new StringBuilder();
        sb.append("EXISTS (\n");
        sb.append("    SELECT 1 FROM ").append(dialect.quote(innerTable))
                .append(" ").append(innerAlias).append("\n");
        sb.append("    WHERE ").append(innerAlias).append(".").append(dialect.quote(innerOutField))
                .append(" = ").append(outerAlias).append(".").append(dialect.quote(outerSelfField));
        if (ruleRawSql != null) {
            sb.append("\n        AND ").append(ruleRawSql);
            prependParams(params, ruleParams);
        }
        sb.append("\n        AND ").append(innerRawSql).append("\n");
        sb.append(")");
        return sb.toString();
    }

    /**
     * IN 级（Many2One / owning One2One）：外层 refKey 落入内层 id 集合的子查询。
     */
    public static String inLevel(String outerAlias, String outerSelfField,
                                 String innerAlias, String innerTable, String innerOutField, String innerRawSql,
                                 List<Object> params, String ruleRawSql, Object[] ruleParams) {
        var dialect = SqlDialectResolver.dialect();
        var sb = new StringBuilder();
        sb.append(outerAlias).append(".").append(dialect.quote(outerSelfField)).append(" IN (\n");
        sb.append("    SELECT ").append(innerAlias).append(".").append(dialect.quote(innerOutField))
                .append(" FROM ").append(dialect.quote(innerTable)).append(" ").append(innerAlias).append("\n");
        sb.append("    WHERE ");
        if (ruleRawSql != null) {
            sb.append(ruleRawSql);
            prependParams(params, ruleParams);
            sb.append("\n        AND ").append(innerRawSql);
        } else {
            sb.append(innerRawSql);
        }
        sb.append("\n)");
        return sb.toString();
    }

    /**
     * owning 侧关系判空：直接落在本表 refKey 列上。
     */
    public static String owningRelationNull(String alias, String refKey, boolean isNull) {
        var refKeySql = SqlDialectResolver.dialect().quote(InjectTools.sqlField(refKey));
        return alias + "." + refKeySql + (isNull ? " IS NULL" : " IS NOT NULL");
    }

    /**
     * 非 owning 侧关系判空：到关联模型表（refTable）上做存在性探测，refKey 为关联表上的外键列。
     */
    public static String nonOwningRelationNull(String outerAlias, String refTable, String subAlias,
                                               String refKey, boolean isNull) {
        var dialect = SqlDialectResolver.dialect();
        var refKeySql = dialect.quote(InjectTools.sqlField(refKey));
        return (isNull ? "NOT " : "") + "EXISTS (\n"
                + "    SELECT 1 FROM " + dialect.quote(refTable) + " " + subAlias + "\n"
                + "    WHERE " + subAlias + "." + refKeySql + " = " + outerAlias + "." + dialect.quote("id") + "\n"
                + ")";
    }

    /**
     * 非 owning 关系判空的 IN 子查询形态（V1 内存级联路径用）：关联表上 refKey 非空的 id 集合。
     */
    public static String relationNullInSubQuery(String relatedModelCode, String refKey) {
        var refKeySql = SqlDialectResolver.dialect().quote(InjectTools.sqlField(refKey));
        return "(select distinct " + refKeySql + " from " + relatedModelCode
                + " where " + refKeySql + " is not null)";
    }

    /**
     * 规则参数插入到内层参数之前，与 SQL 文本中规则先于内层的占位符顺序保持一致。
     */
    private static void prependParams(List<Object> params, Object[] ruleParams) {
        if (ruleParams != null && ruleParams.length > 0) {
            params.addAll(0, Arrays.asList(ruleParams));
        }
    }
}