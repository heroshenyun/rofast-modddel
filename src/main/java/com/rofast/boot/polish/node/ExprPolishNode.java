package com.rofast.boot.polish.node;

import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.tools.Tools;

import java.util.Map;
import java.util.function.Consumer;

public class ExprPolishNode extends AbsPolishNode {

    private PolishExpression expression;

    public ExprPolishNode(PolishExpression expression) {
        if(expression == null){
            throw new IllegalArgumentException("表达式不能为空");
        }
        this.expression = expression;
    }

    private ExprPolishNode(ExprPolishNode other) {
        if(other.expression == null){
            throw new IllegalArgumentException("表达式不能为空");
        }
        this.expression = new PolishExpression(other.expression);
    }

    public PolishExpression getExpression() {
        return expression;
    }

    @Override
    public boolean test(Object obj) {
        try {
            return expression.execute(obj);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public boolean containsField(String field) {
        return field.equals(expression.getField());
    }

    @Override
    public Object getField(String field, JudgeSymbol operator) {
        if (Tools.eq(field, expression.getField())
                && Tools.eq(operator, expression.getOperator())) {
            return expression.getValue();
        }
        return null;
    }

    @Override
    public PolishExpression getExpression(String field, JudgeSymbol operator) {
        if (Tools.eq(field, expression.getField())
                && Tools.eq(operator, expression.getOperator())) {
            return expression;
        }
        return null;
    }

    @Override
    public PolishExpression getMultiLevelExpression() {
        if (expression.getField().contains(".")) {
            return expression;
        }
        return null;
    }

    @Override
    public void checkFieldExists(IReadOnlyDefine define) {
        String field = expression.getField();
        String[] parts = field.split("\\.");
        IReadOnlyDefine curDefine = define;
        for (int i = 0; i < parts.length; i++) {
            IReadOnlyField f = curDefine.getFieldMap().get(parts[i]);
            if (f == null) {
                throw new ParamDisallowedException(
                        "您想要查询的字段:" + field + ",在模型" + curDefine.getModelCode() + "上并不存在"
                );
            }
            if (i < parts.length - 1) {
                if (!Tools.eq(f.getFieldType(), FieldType.Many2One, FieldType.One2One, FieldType.One2Many, FieldType.Many2Many)) {
                    throw new ParamDisallowedException(
                            "字段:" + parts[i] + "不是关系型字段,无法级联访问:" + field
                    );
                }
                if (FieldType.Many2Many.name().equals(f.getFieldType())) {
                    throw new ParamDisallowedException(
                            "Many2Many字段[" + f.getKey() + "]不支持表达式级联查询,仅支持respDesc级联加载:" + field
                    );
                }
                curDefine = ModddelEnvironment.gainModel(f.getRefModel());
                if (curDefine == null) {
                    throw new ParamDisallowedException("字段" + f.getKey() + "关联模型不存在:" + f.getRefModel());
                }
            }
        }
    }

    @Override
    public AbsPolishNode copy() {
        return new ExprPolishNode(this);
    }

    @Override
    public void replaceSelfHolder(Map<String, Object> replaceWith) {
        if (expression != null && Tools.eq(expression.getValueType(),
                ValueType.PLACEHOLDER,
                ValueType.PLACEHOLDER_WITH_QUOTATION,
                ValueType.LIST_PLACEHOLDER,
                ValueType.LIST_PLACEHOLDER_WITH_QUOTATION)) {
            Object val = replaceWith.get(expression.getValue().toString());
            if (val == null) {
                throw new BusinessException("Placeholder '" + expression.getValue() + "' not found in replace map, use buildIgnoreNull() if null is expected");
            }
            expression.replaceHolder(val);
        }
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith) {
        replaceSelfHolderIgnoreNull(replaceWith, false);
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith, boolean inOr) {
        if (expression != null && Tools.eq(expression.getValueType(),
                ValueType.PLACEHOLDER,
                ValueType.PLACEHOLDER_WITH_QUOTATION,
                ValueType.LIST_PLACEHOLDER,
                ValueType.LIST_PLACEHOLDER_WITH_QUOTATION)) {
            Object val = replaceWith.get(expression.getValue().toString());
            if (val == null) {
                expression.setField("1");
                expression.setOperator(JudgeSymbol.EQ);
                expression.setValue(inOr ? 0L : 1L);
                expression.setValueType(ValueType.INTEGER);
            } else {
                expression.replaceHolder(val);
            }
        }
    }

    @Override
    public void forEachExpression(Consumer<PolishExpression> consumer) {
        consumer.accept(expression);
    }

    @Override
    public String toString() {
        return expression.toString();
    }
}
