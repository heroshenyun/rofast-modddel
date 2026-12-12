package com.rofast.boot.repository;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.node.AbsPolishNode;
import com.rofast.boot.polish.node.AndPolishNode;
import com.rofast.boot.polish.node.ExprPolishNode;
import com.rofast.boot.polish.node.NotPolishNode;
import com.rofast.boot.polish.node.OrPolishNode;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.repository.support.SqlBuildResult;
import com.rofast.boot.tools.Tools;

import java.util.List;

/**
 * polish 语法树 → SQL 编译器：把 {@link PolishNotation} 的 AST 编译为 where 条件 SQL。
 * <br/>
 * 编译逻辑是标准 SQL（AND/OR/NOT/IN/LIKE 等），不属于方言；
 * 仅标识符引号、值转义、集合包含（has/not_has）等片段经 {@link ISqlDialect} 产出。
 * polish 包只负责语言解析与内存求值（execute/test），SQL 生成统一收编在本类。
 * <br/>
 * 提供两种编译产物：
 * <ul>
 *     <li>{@link #compile}：参数化 SQL（? 占位 + 参数列表），运行时查询唯一入口；</li>
 *     <li>{@link #compileText}：字面量内联 SQL 文本，供诊断/测试断言使用。</li>
 * </ul>
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class PolishSqlCompiler {

    // ==================== 参数化编译 ====================

    /**
     * 编译 where 条件（不含 where 关键字），空树编译为恒真式 " 1 = 1 "。
     */
    public static SqlBuildResult compile(PolishNotation notation) {
        var result = new SqlBuildResult();
        var root = notation == null ? null : notation.getRootNode();
        if (root == null) {
            result.appendSql(" 1 = 1 ");
            return result;
        }
        compileNode(root, result, SqlDialectResolver.dialect());
        return result;
    }

    private static void compileNode(AbsPolishNode node, SqlBuildResult result, ISqlDialect dialect) {
        if (node instanceof ExprPolishNode exprNode) {
            compileExpression(exprNode.getExpression(), result, dialect);
        } else if (node instanceof AndPolishNode andNode) {
            result.appendSql(" ( ");
            compileNode(andNode.getLeftNode(), result, dialect);
            result.appendSql(" ) AND ( ");
            compileNode(andNode.getRightNode(), result, dialect);
            result.appendSql(" ) ");
        } else if (node instanceof OrPolishNode orNode) {
            result.appendSql(" ( ");
            compileNode(orNode.getLeftNode(), result, dialect);
            result.appendSql(" ) OR ( ");
            compileNode(orNode.getRightNode(), result, dialect);
            result.appendSql(" ) ");
        } else if (node instanceof NotPolishNode notNode) {
            result.appendSql(" NOT ( ");
            compileNode(notNode.getNotNode(), result, dialect);
            result.appendSql(" ) ");
        } else {
            throw new ParamDisallowedException("无法识别的polish节点类型:" + node.getClass().getName());
        }
    }

    private static void compileExpression(PolishExpression expr, SqlBuildResult result, ISqlDialect dialect) {
        if (expr.isTautology()) {
            result.appendSql(" 1 = 1 ");
            return;
        }
        if (expr.getRawSql() != null) {
            result.appendSql(expr.getRawSql());
            if (expr.getRawParams() != null) {
                for (Object p : expr.getRawParams()) {
                    result.addParam(p);
                }
            }
            return;
        }

        var operator = expr.getOperator();
        if (operator == JudgeSymbol.HAS || operator == JudgeSymbol.NOT_HAS) {
            var fragment = dialect.findInSetExpr("?", expr.getSqlField());
            if (operator == JudgeSymbol.NOT_HAS) {
                result.appendSql("NOT (" + fragment + ")");
            } else {
                result.appendSql(fragment);
            }
            result.addParam(expr.getValue());
            return;
        }

        result.appendSql(expr.getSqlField());
        result.appendSql(JudgeSymbol.sqlSymbol(operator));
        appendValue(result, operator, expr.getValue(), expr.getValueType());
    }

    /**
     * 追加参数化的值片段（? 占位 + 参数），LIKE/NOT_LIKE 自动包裹 %。
     */
    public static void appendValue(SqlBuildResult result, JudgeSymbol operator, Object value, ValueType valueType) {
        if (value == null) {
            throw new ParamDisallowedException("appendValue value为空");
        }
        switch (valueType) {
            case LIST_PLACEHOLDER:
            case LIST_PLACEHOLDER_WITH_QUOTATION:
            case LIST:
            case LIST_WITH_QUOTATION:
                if (!(value instanceof List finalValue)) {
                    throw new ParamDisallowedException("value不是list类型:" + value);
                }
                if (finalValue.isEmpty()) {
                    result.appendSql(" ( null ) ");
                    break;
                }
                result.appendSql(" ( ");
                for (int i = 0; i < finalValue.size(); i++) {
                    if (i > 0) {
                        result.appendSql(" , ");
                    }
                    result.appendSql("?");
                    result.addParam(finalValue.get(i));
                }
                result.appendSql(" ) ");
                break;
            case PLACEHOLDER:
            case PLACEHOLDER_WITH_QUOTATION:
            case STRING:
                if (Tools.eq(operator, JudgeSymbol.LIKE, JudgeSymbol.NOT_LIKE)) {
                    result.appendSql("?");
                    result.addParam("%" + value + "%");
                } else {
                    result.appendSql("?");
                    result.addParam(value);
                }
                break;
            case INTEGER:
            case FLOAT:
            case BOOL:
                result.appendSql("?");
                result.addParam(value);
                break;
            case NULL:
                result.appendSql(" null ");
                break;
            default:
                throw new ParamDisallowedException("波兰表达式不支持的值类型:" + valueType + ",value:" + value);
        }
    }

    // ==================== 文本编译（字面量内联） ====================

    /**
     * 编译为字面量内联的 where 条件文本（不含 where 关键字），空树编译为恒真式 " 1 = 1 "。
     * 值转义经方言 escapeValue，仅供诊断/测试断言，运行时查询请走 {@link #compile}。
     */
    public static String compileText(PolishNotation notation) {
        var root = notation == null ? null : notation.getRootNode();
        if (root == null) {
            return " 1 = 1 ";
        }
        return compileNodeText(root, SqlDialectResolver.dialect()).toString();
    }

    private static StringBuilder compileNodeText(AbsPolishNode node, ISqlDialect dialect) {
        if (node instanceof ExprPolishNode exprNode) {
            return compileExpressionText(exprNode.getExpression(), dialect);
        }
        if (node instanceof AndPolishNode andNode) {
            var left = compileNodeText(andNode.getLeftNode(), dialect);
            var right = compileNodeText(andNode.getRightNode(), dialect);
            return new StringBuilder().append(left).append(" and ").append(right);
        }
        if (node instanceof OrPolishNode orNode) {
            var left = compileNodeText(orNode.getLeftNode(), dialect);
            var right = compileNodeText(orNode.getRightNode(), dialect);
            return new StringBuilder().append("(").append(left).append(" or ").append(right).append(")");
        }
        if (node instanceof NotPolishNode notNode) {
            var inner = compileNodeText(notNode.getNotNode(), dialect);
            if (notNode.getNotNode() instanceof ExprPolishNode) {
                if (inner.toString().trim().equals("1 = 1")) {
                    return new StringBuilder(" 1 = 1 ");
                }
                return new StringBuilder().append("not ").append(inner);
            }
            return new StringBuilder().append("not (").append(inner).append(")");
        }
        throw new ParamDisallowedException("无法识别的polish节点类型:" + node.getClass().getName());
    }

    private static StringBuilder compileExpressionText(PolishExpression expr, ISqlDialect dialect) {
        if (expr.isTautology()) {
            return new StringBuilder(" 1 = 1 ");
        }
        if (expr.getRawSql() != null) {
            return new StringBuilder(expr.getRawSql());
        }

        var operator = expr.getOperator();
        if (operator == JudgeSymbol.HAS || operator == JudgeSymbol.NOT_HAS) {
            var sb = new StringBuilder();
            var fragment = dialect.findInSetExpr("'" + dialect.escapeValue(expr.getValue()) + "'", expr.getSqlField());
            if (operator == JudgeSymbol.NOT_HAS) {
                sb.append("NOT (").append(fragment).append(")");
            } else {
                sb.append(fragment);
            }
            return sb;
        }

        var sb = new StringBuilder();
        sb.append(expr.getSqlField());
        sb.append(JudgeSymbol.sqlSymbol(operator));
        sb.append(valueText(operator, expr.getValue(), expr.getValueType()));
        return sb;
    }

    /**
     * 生成字面量内联的值片段，值转义经方言 escapeValue，LIKE/NOT_LIKE 自动包裹 %。
     */
    public static String valueText(JudgeSymbol operator, Object value, ValueType valueType) {
        var dialect = SqlDialectResolver.dialect();
        var sb = new StringBuilder();
        var like = "";
        var more = "";
        if (value == null) {
            throw new ParamDisallowedException("valueText value为空");
        }
        switch (valueType) {
            case LIST_PLACEHOLDER:
            case LIST_PLACEHOLDER_WITH_QUOTATION:
                if (!(value instanceof List finalValue)) {
                    throw new ParamDisallowedException("value不是list类型:" + value);
                }
                if (finalValue.isEmpty()) {
                    sb.append(" ( null ) ");
                    break;
                }
                more = ValueType.LIST_PLACEHOLDER.equals(valueType) ? "" : "'";
                sb.append(" ( ").append(more).append(dialect.escapeValue(finalValue.get(0))).append(more);
                for (int i = 1; i < finalValue.size(); i++) {
                    sb.append(" , ").append(more).append(dialect.escapeValue(finalValue.get(i))).append(more);
                }
                sb.append(" ) ");
                break;
            case LIST:
            case LIST_WITH_QUOTATION:
                List finalValue = (List) value;
                if (finalValue.isEmpty()) {
                    sb.append(" ( null ) ");
                    break;
                }
                more = ValueType.LIST.equals(valueType) ? "" : "'";
                sb.append(" ( ").append(more).append(dialect.escapeValue(finalValue.get(0))).append(more);
                for (int i = 1; i < finalValue.size(); i++) {
                    sb.append(" , ").append(more).append(dialect.escapeValue(finalValue.get(i))).append(more);
                }
                sb.append(" ) ");
                break;
            case PLACEHOLDER:
            case PLACEHOLDER_WITH_QUOTATION:
                more = ValueType.PLACEHOLDER.equals(valueType) && !(value instanceof String) ? "" : "'";
                if (Tools.eq(operator, JudgeSymbol.LIKE, JudgeSymbol.NOT_LIKE)) {
                    like = "%";
                    more = "'";
                }
                sb.append(more).append(like).append(dialect.escapeValue(value)).append(like).append(more);
                break;
            case STRING:
                if (Tools.eq(operator, JudgeSymbol.LIKE, JudgeSymbol.NOT_LIKE)) {
                    like = "%";
                }
                sb.append("'").append(like).append(dialect.escapeValue(value)).append(like).append("'");
                break;
            case INTEGER:
            case FLOAT:
            case BOOL:
            case NULL:
                sb.append(value);
                break;
            default:
                throw new ParamDisallowedException("波兰表达式不支持的值类型:" + valueType + ",value:" + value);
        }
        return sb.toString();
    }
}