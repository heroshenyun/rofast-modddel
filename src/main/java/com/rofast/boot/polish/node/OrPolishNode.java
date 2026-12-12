package com.rofast.boot.polish.node;


import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.support.JudgeSymbol;

import java.util.Map;
import java.util.function.Consumer;

public class OrPolishNode extends AbsPolishNode {

    private final AbsPolishNode leftNode;
    private final AbsPolishNode rightNode;

    public AbsPolishNode getLeftNode() { return leftNode; }
    public AbsPolishNode getRightNode() { return rightNode; }

    public OrPolishNode(AbsPolishNode leftNode, AbsPolishNode rightNode) {
        this.leftNode = leftNode;
        this.rightNode = rightNode;
        if(leftNode == null || rightNode == null) {
            throw new IllegalArgumentException("leftNode and rightNode must not be null");
        }
    }

    private OrPolishNode(OrPolishNode other) {
        if(other.leftNode == null || other.rightNode == null) {
            throw new IllegalArgumentException("leftNode and rightNode must not be null");
        }
        this.leftNode = other.leftNode.copy();
        this.rightNode = other.rightNode.copy();

    }

    @Override
    public boolean test(Object obj) {
        return leftNode.test(obj) || rightNode.test(obj);
    }

    @Override
    public boolean containsField(String field) {
        return leftNode.containsField(field) || rightNode.containsField(field);
    }

    @Override
    public Object getField(String field, JudgeSymbol operator) {
        Object res = leftNode.getField(field, operator);
        if (res != null) {
            return res;
        }
        return rightNode.getField(field, operator);
    }

    @Override
    public PolishExpression getExpression(String field, JudgeSymbol operator) {
        PolishExpression res = leftNode.getExpression(field, operator);
        if (res != null) {
            return res;
        }
        return rightNode.getExpression(field, operator);
    }

    @Override
    public PolishExpression getMultiLevelExpression() {
        PolishExpression res = leftNode.getMultiLevelExpression();
        if (res != null) {
            return res;
        }
        return rightNode.getMultiLevelExpression();
    }

    @Override
    public void checkFieldExists(IReadOnlyDefine define) {
        leftNode.checkFieldExists(define);
        rightNode.checkFieldExists(define);
    }

    @Override
    public AbsPolishNode copy() {
        return new OrPolishNode(this);
    }

    @Override
    public void replaceSelfHolder(Map<String, Object> replaceWith) {
        leftNode.replaceSelfHolder(replaceWith);
        rightNode.replaceSelfHolder(replaceWith);
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith) {
        leftNode.replaceSelfHolderIgnoreNull(replaceWith, true);
        rightNode.replaceSelfHolderIgnoreNull(replaceWith, true);
    }

    @Override
    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith, boolean inOr) {
        leftNode.replaceSelfHolderIgnoreNull(replaceWith, true);
        rightNode.replaceSelfHolderIgnoreNull(replaceWith, true);
    }

    @Override
    public void forEachExpression(Consumer<PolishExpression> consumer) {
        leftNode.forEachExpression(consumer);
        rightNode.forEachExpression(consumer);
    }

    @Override
    public String toString() {
        return "or";
    }
}
