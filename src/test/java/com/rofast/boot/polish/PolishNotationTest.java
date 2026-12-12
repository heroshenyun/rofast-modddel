package com.rofast.boot.polish;


import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.repository.PolishSqlCompiler;
import com.rofast.boot.tools.Tools;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PolishNotationTest {

    // ==================== 构造 & 解析 ====================

    @Test
    void emptyConstructor_shouldReturnDefaultSql() {
        var pn = new PolishNotation();
        assertEquals(" 1 = 1 ", PolishSqlCompiler.compileText(pn));
    }

    @Test
    void stringConstructor_singleExpression() {
        var pn = new PolishNotation("(name eq '张三')");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.contains("name"));
        assertTrue(sql.contains("="));
        assertTrue(sql.contains("'张三'"));
    }

    @Test
    void stringConstructor_multipleAnd() {
        var pn = new PolishNotation("(name eq '张三')(age gt 18)");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.toLowerCase().contains("and"));
    }

    @Test
    void stringConstructor_orExpression() {
        var pn = new PolishNotation("(name eq '张三')or(age gt 18)(status eq 1)");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.toLowerCase().contains("or"));
        assertTrue(sql.toLowerCase().contains("and"));
    }

    @Test
    void stringConstructor_nestedOrInAnd() {
        var pn = new PolishNotation("or(name eq '张三')(age gt 18)(status eq 1)");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.toLowerCase().contains("or"));
    }

    @Test
    void stringConstructor_logicDeletePattern() {
        // 哨兵值语义：存活 eq NOT_DEL_TIME，已删除 not_eq NOT_DEL_TIME
        var pn = new PolishNotation("(name eq '张三')or(delAt eq '" + Tools.NOT_DEL_STR
                + "')(delAt not_eq '" + Tools.NOT_DEL_STR + "')");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.toLowerCase().contains("and"));
        assertTrue(sql.toLowerCase().contains("or"));
    }

    // ==================== addToSelfOr ====================

    @Test
    void addToSelfOr_emptyRoot_shouldReplaceDirectly() {
        var root = new PolishNotation();
        var pn = new PolishNotation("(name eq '张三')");
        root.addToSelfOr(pn);
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.contains("name"));
        assertFalse(sql.toLowerCase().contains("or"));
    }

    @Test
    void addToSelfOr_existingRoot_shouldAddOr() {
        var root = new PolishNotation("(name eq '张三')");
        root.addToSelfOr(new PolishNotation("(age gt 18)"));
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.toLowerCase().contains("or"));
        assertTrue(sql.contains("name"));
        assertTrue(sql.contains("age"));
    }

    @Test
    void addToSelfOr_bothSidesFilled_shouldPreserveAnd() {
        var root = new PolishNotation("(name eq '张三')(age gt 18)");
        root.addToSelfOr(new PolishNotation("(status eq 1)"));
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.toLowerCase().contains("or"));
        assertTrue(sql.toLowerCase().contains("and"));
        assertTrue(sql.contains("status"));
    }

    @Test
    void addToSelfOr_multipleTimes() {
        var root = new PolishNotation("(a eq 1)");
        root.addToSelfOr(new PolishNotation("(b eq 2)"));
        root.addToSelfOr(new PolishNotation("(c eq 3)"));
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.contains("a"));
        assertTrue(sql.contains("b"));
        assertTrue(sql.contains("c"));
        long orCount = countOccurrences(sql.toLowerCase(), "or");
        assertEquals(2, orCount, "三次addToSelfOr应有2个or, sql: " + sql);
    }

    @Test
    void addToSelfOr_emptyNode_shouldThrow() {
        var root = new PolishNotation("(name eq '张三')");
        var empty = new PolishNotation();
        assertThrows(Exception.class, () -> root.addToSelfOr(empty));
    }

    // ==================== addToSelfAnd ====================

    @Test
    void addToSelfAnd_emptyRoot_shouldReplaceDirectly() {
        var root = new PolishNotation();
        root.addToSelfAnd(new PolishNotation("(name eq '张三')"));
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.contains("name"));
    }

    @Test
    void addToSelfAnd_existingRoot_shouldAddAnd() {
        var root = new PolishNotation("(name eq '张三')");
        root.addToSelfAnd(new PolishNotation("(age gt 18)"));
        var sql = PolishSqlCompiler.compileText(root);
        assertTrue(sql.toLowerCase().contains("and"));
        assertTrue(sql.contains("name"));
        assertTrue(sql.contains("age"));
    }

    @Test
    void addToSelfAnd_emptyNode_shouldThrow() {
        var root = new PolishNotation("(name eq '张三')");
        assertThrows(Exception.class, () -> root.addToSelfAnd(new PolishNotation()));
    }

    // ==================== addToSelfNot ====================

    @Test
    void addToSelfNot_shouldWrapWithNot() {
        var pn = new PolishNotation("(name eq '张三')");
        pn.addToSelfNot();
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.toLowerCase().contains("not"));
    }

    // ==================== copy ====================

    @Test
    void copy_shouldCreateIndependentCopy() {
        var original = new PolishNotation("(name eq '张三')");
        var copied = original.copy();
        copied.addToSelfAnd(new PolishNotation("(age gt 18)"));

        assertFalse(PolishSqlCompiler.compileText(original).toLowerCase().contains("and"));
        assertTrue(PolishSqlCompiler.compileText(copied).toLowerCase().contains("and"));
    }

    // ==================== containsField ====================

    @Test
    void containsField_existingField() {
        var pn = new PolishNotation("(name eq '张三')(age gt 18)");
        assertTrue(pn.containsField("name"));
        assertTrue(pn.containsField("age"));
    }

    @Test
    void containsField_nonExistingField() {
        var pn = new PolishNotation("(name eq '张三')");
        assertFalse(pn.containsField("status"));
    }

    @Test
    void containsField_emptyNotation() {
        var pn = new PolishNotation();
        assertFalse(pn.containsField("name"));
    }

    // ==================== getExpression ====================

    @Test
    void getExpression_existingFieldAndOperator() {
        var pn = new PolishNotation("(name eq '张三')");
        var expr = pn.getExpression("name", JudgeSymbol.EQ);
        assertNotNull(expr);
        assertEquals("name", expr.getField());
        assertEquals("张三", expr.getValue());
    }

    @Test
    void getExpression_nonExistingField() {
        var pn = new PolishNotation("(name eq '张三')");
        assertNull(pn.getExpression("age", JudgeSymbol.EQ));
    }

    @Test
    void getExpression_emptyNotation() {
        var pn = new PolishNotation();
        assertNull(pn.getExpression("name", JudgeSymbol.EQ));
    }

    // ==================== test (内存执行) ====================

    @Test
    void test_eqMatch() {
        var pn = new PolishNotation("(name eq '张三')");
        assertTrue(pn.test(Map.of("name", "张三")));
    }

    @Test
    void test_eqNoMatch() {
        var pn = new PolishNotation("(name eq '张三')");
        assertFalse(pn.test(Map.of("name", "李四")));
    }

    @Test
    void test_gtMatch() {
        var pn = new PolishNotation("(age gt 18)");
        assertTrue(pn.test(Map.of("age", 25)));
        assertFalse(pn.test(Map.of("age", 15)));
    }

    @Test
    void test_emptyNotation_alwaysTrue() {
        var pn = new PolishNotation();
        assertTrue(pn.test(Map.of()));
    }

    @Test
    void test_compoundCondition() {
        var pn = new PolishNotation("(name eq '张三')(age gt 18)");
        assertTrue(pn.test(Map.of("name", "张三", "age", 25)));
        assertFalse(pn.test(Map.of("name", "张三", "age", 15)));
        assertFalse(pn.test(Map.of("name", "李四", "age", 25)));
    }

    // ==================== build (占位符替换) ====================

    @Test
    void build_withMap_shouldReplacePlaceholder() {
        var pn = new PolishNotation("(name eq ${name})");
        var built = pn.build(Map.of("name", "张三"));
        var sql = PolishSqlCompiler.compileText(built);
        assertTrue(sql.contains("'张三'"));
    }

    @Test
    void build_shouldNotModifyOriginal() {
        var pn = new PolishNotation("(name eq ${name})");
        pn.build(Map.of("name", "张三"));
        assertTrue(pn.toString().contains("${name}"));
    }

    // ==================== forEachExpression ====================

    @Test
    void forEachExpression_shouldVisitAllNodes() {
        var pn = new PolishNotation("(name eq '张三')(age gt 18)");
        var counter = new AtomicInteger(0);
        pn.forEachExpression(expr -> counter.incrementAndGet());
        assertEquals(2, counter.get());
    }

    @Test
    void forEachExpression_emptyNotation_shouldNotVisit() {
        var pn = new PolishNotation();
        var counter = new AtomicInteger(0);
        pn.forEachExpression(expr -> counter.incrementAndGet());
        assertEquals(0, counter.get());
    }

    // ==================== similar ====================

    @Test
    void similar_shouldAddSimilarQuery() {
        var pn = new PolishNotation();
        pn.similar("content", "测试文本");
        assertTrue(pn.hasSimilarQuery());
        assertEquals(1, pn.getSimilarQueries().size());
        assertEquals("content", pn.getSimilarQueries().get(0).getSourceField());
    }

    @Test
    void similar_withWeight() {
        var pn = new PolishNotation();
        pn.similar("content", "文本", 0.5f);
        assertEquals(0.5f, pn.getSimilarQueries().get(0).getWeight());
    }

    @Test
    void similar_shouldAddTautologyNode() {
        var pn = new PolishNotation();
        pn.similar("content", "文本");
        var sql = PolishSqlCompiler.compileText(pn);
        assertTrue(sql.contains("1 = 1"));
    }

    @Test
    void hasSimilarQuery_defaultFalse() {
        var pn = new PolishNotation("(name eq '张三')");
        assertFalse(pn.hasSimilarQuery());
    }

    @Test
    void embedding_shouldVectorizeSimilarQueries() {
        var pn = new PolishNotation();
        pn.similar("content", "测试");
        assertFalse(pn.getSimilarQueries().get(0).isVectorized());

        pn.embedding(text -> Arrays.toString(new float[]{0.1f, 0.2f, 0.3f}));
        assertTrue(pn.getSimilarQueries().get(0).isVectorized());
    }

    @Test
    void forEachSimilar_shouldVisitAll() {
        var pn = new PolishNotation();
        pn.similar("f1", "v1");
        pn.similar("f2", "v2");
        var counter = new AtomicInteger(0);
        pn.forEachSimilar(sq -> counter.incrementAndGet());
        assertEquals(2, counter.get());
    }

    // ==================== toString ====================

    @Test
    void toString_withSentence_shouldReturnOriginal() {
        var pn = new PolishNotation("(name eq '张三')");
        assertEquals("(name eq '张三')", pn.toString());
    }

    @Test
    void toString_emptyNotation() {
        var pn = new PolishNotation();
        assertEquals("empty", pn.toString());
    }

    // ==================== allowModify ====================

    @Test
    void addToSelfOr_notAllowed_shouldThrow() {
        var pn = new PolishNotation("(name eq '张三')", false);
        assertThrows(Exception.class, () -> pn.addToSelfOr(new PolishNotation("(age gt 18)")));
    }

    @Test
    void addToSelfAnd_notAllowed_shouldThrow() {
        var pn = new PolishNotation("(name eq '张三')", false);
        assertThrows(Exception.class, () -> pn.addToSelfAnd(new PolishNotation("(age gt 18)")));
    }

    @Test
    void addToSelfNot_notAllowed_shouldThrow() {
        var pn = new PolishNotation("(name eq '张三')", false);
        assertThrows(Exception.class, () -> pn.addToSelfNot());
    }

    // ==================== Polish 工具类 ====================

    @Test
    void polishOf_shouldCreateNotation() {
        var pn = Polish.of("(name eq '张三')");
        assertNotNull(pn);
        assertTrue(PolishSqlCompiler.compileText(pn).contains("name"));
    }

    // ==================== 辅助方法 ====================

    private long countOccurrences(String text, String sub) {
        long count = 0;
        int idx = 0;
        while ((idx = text.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }
}
