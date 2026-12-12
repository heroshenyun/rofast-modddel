package com.rofast.boot.polish;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.tools.InjectTools;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;


/**
 * Polish expression class.
 * <br/>
 * This class provides multiple methods for parsing and processing simple Polish expressions.
 * <br/>
 * For a simple Polish expression, it should conform to the following form:
 * <pre>
 *     {@code
 *         (                crtId          eq         '1'          )
 *         |                   |               |           |           |
 *   Left parenthesis      FieldName         Operator    Value      Right parenthesis
 *     }
 * </pre>
 * And the scaffolding does not support nested use of Polish expressions.
 * <br/>
 * Class using example:
 * <pre>
 *     {@code
 *     var polishExpression = new PolishExpression(notation.expression);
 *     }
 * </pre>
 */
@SuppressWarnings({"rawtypes", "unchecked"})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PolishExpression {

    /**
     * The field name in the Polish expression.
     */
    private String field;
    /**
     * Operators of Polish expressions.
     */
    private JudgeSymbol operator;

    /**
     * The type of the value part of the Polish expression.
     */
    private ValueType valueType;
    /**
     * The value in the Polish expression.
     */
    private Object value;
    /**
     * The field name which convert to the database field format in the scaffold in the Polish expression.
     */
    private String sqlField;
    /**
     * The simple name of the field's get method.
     */
    private String fieldGetter;
    //--- 用于组装sql（由 PolishSqlCompiler 消费）----
    private String rawSql;
    private Object[] rawParams;

    /**
     * Constructor function. Constructed based on the provided {@code PolishExpression} instance
     *
     * @param e The provided {@code PolishExpression} instance.
     */
    public PolishExpression(PolishExpression e) {
        this(e.field, e.operator, e.value, e.valueType);
        this.rawSql = e.rawSql;
    }

    public PolishExpression copy() {
        return new PolishExpression(this);
    }

    /**
     * Set the {@code field} field of the current {@code PolishExpression} instance.
     *
     * @param field The {@code field} field value to set.
     */
    public void setField(String field) {
        this.field = field;
        this.fieldGetter = InjectTools.fieldGetter(field);
        this.sqlField = InjectTools.sqlField(field);
    }

    /**
     * Test code.
     *
     * @param obj {@code PolishExpression} object or a fields map.
     * @return The test result.
     * @throws NoSuchMethodException     If a particular method cannot be found.
     * @throws InvocationTargetException If an exception is thrown by the called method or constructor.
     * @throws IllegalAccessException    If there is insufficient permission when calling a method or accessing a field.
     */
    public boolean execute(Object obj) throws NoSuchMethodException, InvocationTargetException, IllegalAccessException {
        if (isTautology()) {
            return true;
        }
        Object value1;
        if (obj instanceof Map) {
            value1 = ((Map) obj).get(this.field);
        } else {
            var method = resolveGetter(obj.getClass(), this.fieldGetter);
            if (method == null) {
                throw new NoSuchMethodException(this.fieldGetter + " not found on " + obj.getClass().getName());
            }
            method.setAccessible(true);
            value1 = method.invoke(obj);
        }


        return switch (this.operator) {
            case EQ -> Tools.eq(value1, value);
            case NOT_EQ -> !Tools.eq(value1, value);
            case GT -> value1 != null && compareNumbers(value1, value) > 0;
            case GTE -> value1 != null && compareNumbers(value1, value) >= 0;
            case LT -> value1 != null && compareNumbers(value1, value) < 0;
            case LTE -> value1 != null && compareNumbers(value1, value) <= 0;
            case IN -> value1 != null && Tools.eq(value1, ((List) value).toArray());
            case NOT_IN -> value1 != null && !Tools.eq(value1, ((List) value).toArray());
            case LIKE -> value1 != null && Tools.like((String) value1, (String) value);
            case NOT_LIKE -> value1 != null && !Tools.like((String) value1, (String) value);
            case IS -> value1 == null;
            case IS_NOT -> value1 != null;
            case HAS -> containsInList(value1, value);
            case NOT_HAS -> !containsInList(value1, value);
            default -> throw new ParamDisallowedException("PolishExpression暂不支持的操作符:" + operator);
        };

    }

    /**
     * 沿类层级（含父类）查找无参 getter，解决继承字段（如 DbModddel 的 delAt/crtAt）
     * 在内存求值时 getDeclaredMethod 只查本类导致 NoSuchMethodException 的问题。
     */
    private static Method resolveGetter(Class<?> clazz, String getterName) {
        for (Class<?> c = clazz; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(getterName);
            } catch (NoSuchMethodException ignored) {
                // 继续向父类查找
            }
        }
        return null;
    }

    private static boolean containsInList(Object fieldValue, Object target) {
        if (fieldValue == null || target == null) {
            return false;
        }
        String targetStr = target.toString();
        if (fieldValue instanceof List<?> list) {
            for (Object item : list) {
                if (targetStr.equals(String.valueOf(item))) {
                    return true;
                }
            }
            return false;
        }
        String str = fieldValue.toString();
        for (String item : str.split(",")) {
            if (targetStr.equals(item.trim())) {
                return true;
            }
        }
        return false;
    }

    private static int compareNumbers(Object a, Object b) {
        if (a instanceof Number && b instanceof Number) {
            return Double.compare(((Number) a).doubleValue(), ((Number) b).doubleValue());
        }
        if (a instanceof Comparable) {
            return ((Comparable) a).compareTo(b);
        }
        throw new ParamDisallowedException("无法比较: " + a + " 和 " + b);
    }

    /**
     * Constructor function.
     *
     * @param field     The initialized field name.
     * @param operator  The initialized operator.
     * @param value     The initialized value.
     * @param valueType The initialized type of the value.
     */
    public PolishExpression(String field, JudgeSymbol operator, Object value, ValueType valueType) {
        checkDelAtNullSyntax(field, operator);
        this.field = field;
        this.operator = operator;
        this.value = value;
        this.valueType = valueType;

        this.fieldGetter = InjectTools.fieldGetter(field);
        this.sqlField = InjectTools.sqlField(field);

    }


    /**
     * Replace the field information of the current {@code PolishExpression} object with that of the specified
     * {@code PolishExpression} object.
     *
     * @param e the specified {@code PolishExpression} object.
     */
    public void replaceWith(PolishExpression e) {
        this.field = e.field;
        this.operator = e.operator;
        this.value = e.value;
        this.valueType = e.valueType;
        this.rawSql = e.rawSql;

        this.fieldGetter = InjectTools.fieldGetter(field);
        this.sqlField = InjectTools.sqlField(field);
    }

    /**
     * Replaces the value field of the current object with the specified object.
     *
     * @param value The specified object to set.
     */
    public void replaceHolder(Object value) {
        this.value = value;
    }

    /**
     * delAt 已改为哨兵值语义（存活 = {@link Tools#NOT_DEL_TIME}，列 NOT NULL），
     * (delAt is null) 恒假、(delAt is_not null) 恒真，静默放行会造成权限泄露，
     * 故在构造期硬拒绝，强制调用方改用 eq/not_eq 哨兵值写法。
     */
    public static void checkDelAtNullSyntax(String field, JudgeSymbol operator) {
        if ("delAt".equals(field) && (operator == JudgeSymbol.IS || operator == JudgeSymbol.IS_NOT)) {
            throw new ParamDisallowedException(
                    "delAt 不再使用 null 语义，禁止 (delAt is null)/(delAt is_not null)；" +
                    "存活请用 (delAt eq '" + Tools.NOT_DEL_STR + "')，已删除请用 (delAt not_eq '" + Tools.NOT_DEL_STR + "')");
        }
    }

    /**
     * 判断当前表达式是否为恒真占位表达式（如 1 eq 1）。
     * 用于在字段校验、多级查询等流程中跳过对该表达式的处理。
     */
    public boolean isTautology() {
        return "1".equals(field) && operator == JudgeSymbol.EQ
                && value != null && "1".equals(value.toString());
    }
}
