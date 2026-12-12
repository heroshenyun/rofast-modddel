package com.rofast.boot.polish.node;

import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;

import java.util.Map;
import java.util.function.Consumer;

public class NotPolishNode extends AbsPolishNode {

    private final AbsPolishNode notNode;

    public AbsPolishNode getNotNode() { return notNode; }

    public NotPolishNode(AbsPolishNode notNode) {
        if(notNode == null) {
            throw new IllegalArgumentException("notNode must not be null");
        }
        this.notNode = notNode;

    }

    private NotPolishNode(NotPolishNode other) {
        if(other.notNode == null) {
            throw new IllegalArgumentException("notNode must not be null");
        }
        this.notNode = other.notNode.copy();

    }

    @Override
    public boolean test(Object obj) {
        return !notNode.test(obj);
    }

    @Override
    public boolean containsField(String field) {
        return notNode.containsField(field);
    }

    @Override
    public Object getField(String field, JudgeSymbol operator) {
        return notNode.getField(field, operator);
    }

    @Override
    public PolishExpression getExpression(String field, JudgeSymbol operator) {
        return notNode.getExpression(field, operator);
    }

    @Override
    public PolishExpression getMultiLevelExpression() {
        return notNode.getMultiLevelExpression();
    }

    @Override
    public void checkFieldExists(IReadOnlyDefine define) {
        notNode.checkFieldExists(define);
    }

    @Override
    public AbsPolishNode copy() {
        return new NotPolishNode(this);
    }

    @Override
    public void replaceSelfHolder(Map<String, Object> replaceWith) {
        notNode.replaceSelfHolder(replaceWith);
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith) {
        notNode.replaceSelfHolderIgnoreNull(replaceWith);
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith, boolean inOr) {
        notNode.replaceSelfHolderIgnoreNull(replaceWith, !inOr);
    }

    @Override
    public void forEachExpression(Consumer<PolishExpression> consumer) {
        notNode.forEachExpression(consumer);
    }

    @Override
    public String toString() {
        return "not";
    }
}
