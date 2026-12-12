package com.rofast.boot.core.db.handler;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.tools.InjectTools;
import com.rofast.boot.tools.Tools;

import static com.rofast.boot.core.Modddel.ID;

class RelationChain {

    private final String[] fields;
    private final String[] refModels;
    private final String[] tables;
    private final String[] alias;
    private final String[] selfFs;
    private final String[] outFs;
    private final int depth;

    private RelationChain(String[] fields, String[] refModels, String[] tables,
                          String[] alias, String[] selfFs, String[] outFs, int depth) {
        this.fields = fields;
        this.refModels = refModels;
        this.tables = tables;
        this.alias = alias;
        this.selfFs = selfFs;
        this.outFs = outFs;
        this.depth = depth;
    }

    static RelationChain resolve(String dotField, IReadOnlyDefine rootDefine, String rootAlias, int[] aliasCounter) {
        String[] fields = dotField.split("\\.");
        int len = fields.length;
        String[] refModels = new String[len];
        String[] tables = new String[len];
        String[] alias = new String[len];
        String[] selfFs = new String[len];
        String[] outFs = new String[len];

        IReadOnlyDefine curDefine = rootDefine;
        alias[0] = rootAlias;
        int actualDepth = 0;

        for (int i = 0; i < len; i++) {
            IReadOnlyField curField = curDefine.getFieldMap().get(fields[i]);
            if (curField == null) {
                throw new ParamDisallowedException(
                        "模型" + curDefine.getModelCode() + "不存在字段:" + fields[i]);
            }
            tables[i] = curDefine.getTable();
            refModels[i] = curDefine.getModelCode();

            var type = curField.getFieldType();
            if (Tools.eq(type, FieldType.Many2One) || Tools.eq(type, FieldType.One2One) && curField.getOwning()) {
                selfFs[i] = InjectTools.sqlField(curField.getRefKey());
                outFs[i + 1] = ID;
            } else if (Tools.eq(type, FieldType.One2Many) || Tools.eq(type, FieldType.One2One) && !curField.getOwning()) {
                selfFs[i] = ID;
                outFs[i + 1] = InjectTools.sqlField(curField.getRefKey());
            } else if (Tools.eq(type, FieldType.Many2Many)) {
                throw new ParamDisallowedException(
                        "Many2Many字段[" + fields[i] + "]不支持表达式级联查询,仅支持respDesc级联加载");
            } else {
                selfFs[i] = InjectTools.sqlField(fields[i]);
                actualDepth = i;
                return new RelationChain(fields, refModels, tables, alias, selfFs, outFs, actualDepth);
            }

            curDefine = ModddelEnvironment.gainModel(curField.getRefModel());
            if (curDefine == null) {
                throw new ParamDisallowedException(
                        "字段" + curField.getKey() + "关联模型不存在:" + curField.getRefModel());
            }
            alias[i + 1] = rootAlias + aliasCounter[0];
            aliasCounter[0]++;
            actualDepth = i + 1;
        }
        return new RelationChain(fields, refModels, tables, alias, selfFs, outFs, actualDepth);
    }

    String[] getRefModels() { return refModels; }
    String[] getTables() { return tables; }
    String[] getAlias() { return alias; }
    String[] getSelfFs() { return selfFs; }
    String[] getOutFs() { return outFs; }
    int getDepth() { return depth; }
    String getAliasAt(int i) { return alias[i]; }
    String getTableAt(int i) { return tables[i]; }
    String getSelfFAt(int i) { return selfFs[i]; }
    String getOutFAt(int i) { return outFs[i]; }
    String getRefModelAt(int i) { return refModels[i]; }
}
