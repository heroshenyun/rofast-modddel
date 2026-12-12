package com.rofast.boot.polish.node;

import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;

import java.util.Map;
import java.util.function.Consumer;

public abstract class AbsPolishNode {

    public abstract boolean test(Object obj);

    public abstract boolean containsField(String field);

    public abstract Object getField(String field, JudgeSymbol operator);

    public abstract PolishExpression getExpression(String field, JudgeSymbol operator);

    public abstract PolishExpression getMultiLevelExpression();

    public abstract void checkFieldExists(IReadOnlyDefine define);

    public abstract AbsPolishNode copy();

    public abstract void replaceSelfHolder(Map<String, Object> replaceWith);

    public abstract void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith);

    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith, boolean inOr) {
        replaceSelfHolderIgnoreNull(replaceWith);
    }

    public abstract void forEachExpression(Consumer<PolishExpression> consumer);
}
