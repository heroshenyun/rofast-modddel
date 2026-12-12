package com.rofast.boot.core.db.handler;

import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.*;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.repository.RelationSqlCompiler;
import com.rofast.boot.tools.Tools;

import java.util.List;
import java.util.stream.Collectors;

import static com.rofast.boot.core.Modddel.ID;

public class MultiQueryV1Handler extends AbstractMultiQueryHandler {

    public MultiQueryV1Handler(DbModddel<?> dbModddel) {
        super(dbModddel);
    }

    @Override
    public PolishNotation apply(PolishNotation polishNotation, IReadOnlyDefine define, String rootAlias) {
        return applyRuleAndMultiQuery(polishNotation, define);
    }

    public PolishNotation applyRuleAndMultiQuery(PolishNotation polishNotation, IReadOnlyDefine define) {
        polishNotation = dbModddel.applyDataFilter(polishNotation);
        polishNotation = resolveRelationNull(polishNotation, define);

        PolishExpression multiLevelExpression = polishNotation == null ? null : polishNotation.getMultiLevelExpression();
        while (multiLevelExpression != null) {
            PolishExpression newExpression = executeAndBuildNew(define, new PolishExpression(multiLevelExpression));
            multiLevelExpression.replaceWith(newExpression);
            multiLevelExpression = polishNotation.getMultiLevelExpression();
        }
        return polishNotation;
    }

    private PolishExpression executeAndBuildNew(IReadOnlyDefine define1, PolishExpression expression1) {
        String[] fs = expression1.getField().split("\\.", 2);
        String before = fs[0];
        String after = fs[1];

        var field1 = define1.getFieldMap().get(before);
        if (field1 == null || !Tools.eq(field1.getFieldType(), FieldType.Many2One, FieldType.One2Many, FieldType.One2One, FieldType.Many2Many)) {
            throw new ParamDisallowedException(
                    before + "不是模型上的字段,或者不是关系型字段,模型:" + define1.getModelCode());
        }
        expression1.setField(after);

        PolishNotation polish2 = new PolishNotation(expression1);
        IReadOnlyDefine define2 = ModddelEnvironment.gainModel(field1.getRefModel());

        JudgeSymbol resOperator = JudgeSymbol.IN;
        String resField = ID;
        List<String> resValues = null;

        if (Tools.eq(field1.getFieldType(), FieldType.Many2One)) {
            resField = field1.getRefKey();
            assert define2 != null;
            List<Modddel> list2 = dbModddel.env(field1.getRefModel()).select(polish2, PolishConfig.all().fields(ID));
            resValues = list2.stream().map(Modddel::getId).collect(Collectors.toList());
        } else if (FieldType.One2One.name().equals(field1.getFieldType())) {
            if (Boolean.TRUE.equals(field1.getOwning())) {
                resField = field1.getRefKey();
                assert define2 != null;
                List<Modddel> list2 = dbModddel.env(field1.getRefModel()).select(polish2, PolishConfig.all().fields(ID));
                resValues = (List<String>) list2.stream().map(Modddel::getId).collect(java.util.stream.Collectors.toList());
            } else {
                List list2 = dbModddel.env(field1.getRefModel()).select(polish2, PolishConfig.all().fields(field1.getRefKey()));
                var refField2 = define2.getFieldMap().get(field1.getRefKey());
                resValues = (List<String>) list2.stream().map(i -> (String) ((Modddel) i).callGetter(refField2)).distinct().collect(java.util.stream.Collectors.toList());
            }
        } else {
            if (FieldType.Many2Many.name().equals(field1.getFieldType())) {
                throw new ParamDisallowedException(
                        "Many2Many字段[" + before + "]不支持表达式级联查询,仅支持respDesc级联加载");
            }
            List list2 = dbModddel.env(field1.getRefModel()).select(polish2, PolishConfig.all().fields(field1.getRefKey()));
            var refField2 = define2.getFieldMap().get(field1.getRefKey());
            resValues = (List<String>) list2.stream().map(i -> (String) ((Modddel) i).callGetter(refField2)).distinct().collect(java.util.stream.Collectors.toList());
        }

        return new PolishExpression(resField, resOperator, resValues, ValueType.LIST_WITH_QUOTATION);
    }

    private PolishNotation resolveRelationNull(PolishNotation notation, IReadOnlyDefine define) {
        if (notation == null) return null;
        notation.forEachExpression(expr -> tryResolveRelationNull(expr, define));
        return notation;
    }

    private void tryResolveRelationNull(PolishExpression expr, IReadOnlyDefine define) {
        if (!Tools.eq(expr.getOperator(), JudgeSymbol.IS, JudgeSymbol.IS_NOT)) return;

        String fieldName = expr.getField();
        if (fieldName == null || fieldName.contains(".")) return;

        var field = define.getFieldMap().get(fieldName);
        if (field == null) return;
        if (!Tools.eq(field.getFieldType(), FieldType.Many2One, FieldType.One2One, FieldType.One2Many, FieldType.Many2Many)) return;

        boolean isNull = Tools.eq(expr.getOperator(), JudgeSymbol.IS);

        if (isOwningSide(field)) {
            expr.setField(field.getRefKey());
        } else {
            String subQuery = buildRelationNullSubQuery(field.getRefModel(), field.getRefKey());
            expr.setField(ID);
            expr.setOperator(isNull ? JudgeSymbol.NOT_IN : JudgeSymbol.IN);
            expr.setRawSql(subQuery);
            expr.setValue("null");
            expr.setValueType(ValueType.NULL);
        }
    }

    private String buildRelationNullSubQuery(String relatedModelCode, String refKey) {
        return RelationSqlCompiler.relationNullInSubQuery(relatedModelCode, refKey);
    }
}
