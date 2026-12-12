package com.rofast.boot.core.db.handler;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.*;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.repository.PolishSqlCompiler;
import com.rofast.boot.repository.RelationSqlCompiler;
import com.rofast.boot.repository.support.SqlBuildResult;
import com.rofast.boot.tools.Tools;

import java.util.*;

import static com.rofast.boot.core.Modddel.ID;

public class MultiQueryV2Handler extends AbstractMultiQueryHandler {

    private static final ThreadLocal<Set<String>> VISITING_MODELS = ThreadLocal.withInitial(HashSet::new);

    public MultiQueryV2Handler(Modddel<?> dbModddel) {
        super(dbModddel);
    }

    @Override
    public PolishNotation apply(PolishNotation polishNotation, IReadOnlyDefine define, String rootAlias) {
        return applyMultiQueryV2(polishNotation, define, rootAlias);
    }

    public PolishNotation applyMultiQueryV2(PolishNotation polishNotation, IReadOnlyDefine define, String rootAlias) {
        int[] aliasCounter = {1};
        polishNotation.forEachExpression(expr -> {
            String field = expr.getField();
            if (field == null) {
                throw new ParamDisallowedException("表达式字段为空");
            }
            if (expr.isTautology()) {
                return;
            }
            if (resolveRelationNull(expr, define, rootAlias)) {
                return;
            }
            if (!field.contains(".")) {
                return;
            }
            RelationChain chain = RelationChain.resolve(field, define, rootAlias, aliasCounter);
            buildRawSql(expr, chain);
        });
        return polishNotation;
    }

    private void buildRawSql(PolishExpression expr, RelationChain chain) {
        String rawSql = expr.getRawSql();
        List<Object> rawParams = new ArrayList<>();
        boolean isTail = true;
        Set<String> visiting = VISITING_MODELS.get();

        for (int i = chain.getDepth(); i >= 0; i--) {
            String ruleRawSql = null;
            Object[] ruleParams = null;

            String modelCode = chain.getRefModelAt(i);
            IReadOnlyDefine curModel = ModddelEnvironment.gainModel(modelCode);
            if (curModel != null && visiting.add(modelCode)) {
                try {
                    Modddel<?> curModddel = dbModddel.env(modelCode);
                    PolishNotation rulePolish = curModddel.applyDataFilter(null);
                    if (rulePolish != null) {
                        rulePolish = applyMultiQueryV2(rulePolish, curModel, chain.getAliasAt(i) + "_");
                        SqlBuildResult ruleResult = PolishSqlCompiler.compile(rulePolish);
                        ruleRawSql = ruleResult.getSql().trim();
                        ruleParams = ruleResult.getParamsArray();
                    }
                } finally {
                    visiting.remove(modelCode);
                }
            }

            if (isTail) {
                rawSql = RelationSqlCompiler.tailCondition(chain.getAliasAt(i), chain.getSelfFAt(i),
                        expr, rawParams, ruleRawSql, ruleParams);
                isTail = false;
            } else if (Tools.eq(chain.getSelfFAt(i), ID)) {
                rawSql = RelationSqlCompiler.existsLevel(chain.getAliasAt(i + 1), chain.getTableAt(i + 1),
                        chain.getOutFAt(i + 1), chain.getAliasAt(i), chain.getSelfFAt(i),
                        rawSql, rawParams, ruleRawSql, ruleParams);
            } else {
                rawSql = RelationSqlCompiler.inLevel(chain.getAliasAt(i), chain.getSelfFAt(i),
                        chain.getAliasAt(i + 1), chain.getTableAt(i + 1), chain.getOutFAt(i + 1),
                        rawSql, rawParams, ruleRawSql, ruleParams);
            }
        }

        expr.setRawSql(rawSql);
        expr.setRawParams(rawParams.toArray());
    }

    private boolean resolveRelationNull(PolishExpression expr, IReadOnlyDefine define, String rootAlias) {
        if (!Tools.eq(expr.getOperator(), JudgeSymbol.IS, JudgeSymbol.IS_NOT)) {
            return false;
        }
        String field = expr.getField();
        if (field == null) {
            return false;
        }
        boolean isNull = Tools.eq(expr.getOperator(), JudgeSymbol.IS);

        String[] fields = field.split("\\.");
        IReadOnlyDefine curDefine = define;
        int relationSteps = 0;

        for (int i = 0; i < fields.length; i++) {
            IReadOnlyField f = curDefine.getFieldMap().get(fields[i]);
            if (f == null) {
                throw new ParamDisallowedException("模型" + curDefine.getModelCode() + "不存在字段:" + fields[i]);
            }
            if (i < fields.length - 1) {
                if (!Tools.eq(f.getFieldType(), FieldType.Many2One, FieldType.One2One, FieldType.One2Many, FieldType.Many2Many)) {
                    return false;
                }
                if (FieldType.Many2Many.name().equals(f.getFieldType())) {
                    throw new ParamDisallowedException(
                            "Many2Many字段[" + fields[i] + "]不支持表达式级联查询,仅支持respDesc级联加载");
                }
                curDefine = ModddelEnvironment.gainModel(f.getRefModel());
                if (curDefine == null) {
                    throw new ParamDisallowedException("字段" + f.getKey() + "关联模型不存在:" + f.getRefModel());
                }
                relationSteps++;
            } else {
                if (!Tools.eq(f.getFieldType(), FieldType.Many2One, FieldType.One2One, FieldType.One2Many, FieldType.Many2Many)) {
                    return false;
                }
                if (FieldType.Many2Many.name().equals(f.getFieldType())) {
                    throw new ParamDisallowedException(
                            "Many2Many字段[" + fields[i] + "]不支持表达式级联查询,仅支持respDesc级联加载");
                }
                String lastAlias = relationSteps > 0 ? rootAlias + relationSteps : rootAlias;
                boolean isOwning = isOwningSide(f);

                if (isOwning) {
                    expr.setRawSql(RelationSqlCompiler.owningRelationNull(lastAlias, f.getRefKey(), isNull));
                } else {
                    // 子查询探测的是关联模型表（外键所在表），而非字段所在模型表
                    IReadOnlyDefine refDefine = ModddelEnvironment.gainModel(f.getRefModel());
                    if (refDefine == null) {
                        throw new ParamDisallowedException("字段" + f.getKey() + "关联模型不存在:" + f.getRefModel());
                    }
                    expr.setRawSql(RelationSqlCompiler.nonOwningRelationNull(lastAlias, refDefine.getTable(),
                            rootAlias + "_rn", f.getRefKey(), isNull));
                }
                return true;
            }
        }
        return false;
    }
}
