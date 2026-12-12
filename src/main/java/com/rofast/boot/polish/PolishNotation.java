package com.rofast.boot.polish;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.node.AbsPolishNode;
import com.rofast.boot.polish.node.AndPolishNode;
import com.rofast.boot.polish.node.ExprPolishNode;
import com.rofast.boot.polish.node.NotPolishNode;
import com.rofast.boot.polish.node.OrPolishNode;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.PolishReader;
import com.rofast.boot.polish.support.SimilarQuery;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.tools.Convertor;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

public class PolishNotation {

    @Getter
    private AbsPolishNode rootNode;
    private String sentence;
    private boolean allowModify = true;

    @JsonIgnore
    private List<SimilarQuery> similarQueries = new ArrayList<>();

    public PolishNotation() {
    }

    public PolishNotation(PolishExpression expression) {
        this.rootNode = new ExprPolishNode(expression);
    }

    public PolishNotation(String sentence) {
        this.sentence = sentence.trim();
        this.rootNode = PolishReader.read(this.sentence);
        var parsed = PolishReader.drainParsedSimilarQueries();
        if (!parsed.isEmpty()) {
            this.similarQueries.addAll(parsed);
        }
    }

    public PolishNotation(String sentence, boolean allowModify) {
        this(sentence);
        this.allowModify = allowModify;
    }

    private PolishNotation(PolishNotation other) {
        this.sentence = other.sentence;
        if (other.rootNode != null) {
            this.rootNode = other.rootNode.copy();
        }
        this.similarQueries = new ArrayList<>(other.similarQueries);
    }

    public PolishNotation copy() {
        return new PolishNotation(this);
    }

    // ===================== similar 流式 API =====================

    public PolishNotation similar(String fieldOrSource, Object value) {
        return similar(fieldOrSource, value, 1.0f);
    }

    public PolishNotation similar(String fieldOrSource, Object value, float weight) {
        SimilarQuery sq = new SimilarQuery(fieldOrSource, value, weight);
        this.similarQueries.add(sq);
        PolishExpression tautology = new PolishExpression("1", JudgeSymbol.EQ, 1L, ValueType.INTEGER);
        ExprPolishNode node = new ExprPolishNode(tautology);
        if (rootNode == null) {
            rootNode = node;
        } else {
            rootNode = new AndPolishNode(rootNode, node);
        }
        return this;
    }

    @JsonIgnore
    public List<SimilarQuery> getSimilarQueries() {
        return similarQueries;
    }

    public boolean hasSimilarQuery() {
        return similarQueries != null && !similarQueries.isEmpty();
    }



    // ===================== embedding =====================

    public PolishNotation embedding(Function<String, String> function) {
        for (var sq : similarQueries) {
            if (!sq.isVectorized() && sq.getRawValue() != null) {
                String vectorString = function.apply(sq.getRawValue().toString());
                sq.setVectorString(vectorString);
            }
        }
        return this;
    }

    // ===================== 原有方法 =====================

    public void addToSelfAnd(PolishNotation outNotation) {
        if (Boolean.FALSE.equals(allowModify)) {
            throw new OperationDisallowedException(
                    "逻辑树已经构建完成,并且被设置成不能修改,所以无法添加新的节点!,语句:" + sentence);
        }
        if (outNotation.rootNode == null) {
            throw new ParamDisallowedException(
                    "不允许将空的PolishNotation加入逻辑树，调用方应先判空再调用,语句:" + sentence);
        }
        if (rootNode == null) {
            rootNode = outNotation.rootNode;
        } else {
            rootNode = new AndPolishNode(rootNode, outNotation.rootNode);
        }
        if (outNotation.similarQueries != null) {
            this.similarQueries.addAll(outNotation.similarQueries);
        }
    }

    public void addToSelfOr(PolishNotation outNotation) {
        if (Boolean.FALSE.equals(allowModify)) {
            throw new OperationDisallowedException(
                    "逻辑树已经构建完成,并且被设置成不能修改,所以无法添加新的节点!,语句:" + sentence);
        }
        if (outNotation.rootNode == null) {
            throw new ParamDisallowedException(
                    "不允许将空的PolishNotation加入逻辑树，调用方应先判空再调用,语句:" + sentence);
        }
        if (rootNode == null) {
            rootNode = outNotation.rootNode;
        } else {
            rootNode = new OrPolishNode(rootNode, outNotation.rootNode);
        }
        if (outNotation.similarQueries != null) {
            this.similarQueries.addAll(outNotation.similarQueries);
        }
    }

    public void addToSelfNot() {
        if (Boolean.FALSE.equals(allowModify)) {
            throw new OperationDisallowedException(
                    "逻辑树已经构建完成,并且被设置成不能修改,所以无法添加新的节点!,语句:" + sentence);
        }
        rootNode = new NotPolishNode(rootNode);
    }

    public boolean containsField(String field) {
        if (rootNode == null) {
            return false;
        }
        return rootNode.containsField(field);
    }

    public Object getField(String field, JudgeSymbol operator) {
        if (rootNode == null) {
            return null;
        }
        return rootNode.getField(field, operator);
    }

    public PolishExpression getExpression(String field, JudgeSymbol operator) {
        if (rootNode == null) {
            return null;
        }
        return rootNode.getExpression(field, operator);
    }

    public PolishExpression getMultiLevelExpression() {
        if (Boolean.FALSE.equals(allowModify)) {
            throw new ParamDisallowedException(
                    "获取多级表达式对象会有修改原有语法树的可能性,按照设置禁止访问,建议可以通过构造方法复制出一个新的对象操作,原语句:" + sentence
            );
        }
        if (rootNode == null) {
            return null;
        }
        return rootNode.getMultiLevelExpression();
    }

    public boolean test(Object obj) {
        if (rootNode == null) {
            return true;
        }
        try {
            return rootNode.test(obj);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void checkFieldExists(IReadOnlyDefine define) {
        if (rootNode != null) {
            rootNode.checkFieldExists(define);
        }
    }

    public PolishNotation build(Map<String, Object> replaceWith) {
        var po = this.copy();
        po.replaceSelfHolder(replaceWith);
        for (var sq : po.similarQueries) {
            if (sq.getRawValue() instanceof String key) {
                Object val = replaceWith.get(key);
                if (val == null) {
                    throw new BusinessException("SimilarQuery placeholder '" + key + "' not found in replace map");
                }
                sq.setRawValue(val);
            }
        }
        return po;
    }

    public PolishNotation build(Modddel<?> replaceWith) {
        var map = Convertor.toMap(replaceWith);
        var po = this.copy();
        po.replaceSelfHolder(map);
        for (var sq : po.similarQueries) {
            if (sq.getRawValue() instanceof String key) {
                Object val = map.get(key);
                if (val == null) {
                    throw new BusinessException("SimilarQuery placeholder '" + key + "' not found in replace map");
                }
                sq.setRawValue(val);
            }
        }
        return po;
    }

    public PolishNotation buildIgnoreNull(Map<String, Object> replaceWith) {
        var po = this.copy();
        po.replaceSelfHolderIgnoreNull(replaceWith);
        for (var sq : po.similarQueries) {
            if (sq.getRawValue() instanceof String key) {
                Object val = replaceWith.get(key);
                if (val != null) {
                    sq.setRawValue(val);
                }
            }
        }
        return po;
    }

    public PolishNotation buildIgnoreNull(Modddel<?> replaceWith) {
        var map = Convertor.toMap(replaceWith);
        var po = this.copy();
        po.replaceSelfHolderIgnoreNull(map);
        for (var sq : po.similarQueries) {
            if (sq.getRawValue() instanceof String key) {
                Object val = map.get(key);
                if (val != null) {
                    sq.setRawValue(val);
                }
            }
        }
        return po;
    }

    public void replaceSelfHolder(Map<String, Object> replaceWith) {
        if (rootNode != null) {
            rootNode.replaceSelfHolder(replaceWith);
        }
    }

    public void replaceSelfHolderIgnoreNull(Map<String, Object> replaceWith) {
        if (rootNode != null) {
            rootNode.replaceSelfHolderIgnoreNull(replaceWith);
        }
    }

    public void forEachExpression(Consumer<PolishExpression> consumer) {
        if (rootNode != null) {
            rootNode.forEachExpression(consumer);
        }
    }

    public void forEachSimilar(Consumer<SimilarQuery> consumer) {
        if (similarQueries != null) {
            similarQueries.forEach(consumer);
        }
    }

    @Override
    public String toString() {
        if (sentence != null) {
            return this.sentence;
        }
        if (rootNode != null) {
            return rootNode.toString();
        }
        return "empty";
    }

}
