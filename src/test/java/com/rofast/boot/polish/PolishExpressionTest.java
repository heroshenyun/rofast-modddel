package com.rofast.boot.polish;

import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.repository.PolishSqlCompiler;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PolishExpressionTest {

    @Test
    void constructor_shouldSetFields() {
        var expr = new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING);
        assertEquals("name", expr.getField());
        assertEquals(JudgeSymbol.EQ, expr.getOperator());
        assertEquals("张三", expr.getValue());
        assertEquals(ValueType.STRING, expr.getValueType());
    }

    @Test
    void copy_shouldCreateIndependentCopy() {
        var original = new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING);
        var copied = original.copy();
        assertEquals(original.getField(), copied.getField());
        assertEquals(original.getValue(), copied.getValue());
    }

    @Test
    void isTautology_trueCase() {
        var expr = new PolishExpression("1", JudgeSymbol.EQ, 1L, ValueType.INTEGER);
        assertTrue(expr.isTautology());
    }

    @Test
    void isTautology_falseCase() {
        var expr = new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING);
        assertFalse(expr.isTautology());
    }

    @Test
    void compileText_stringEq() {
        var expr = new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING);
        var sql = PolishSqlCompiler.compileText(new PolishNotation(expr));
        assertTrue(sql.contains("name"));
        assertTrue(sql.contains("="));
        assertTrue(sql.contains("'张三'"));
    }

    @Test
    void compileText_integerGt() {
        var expr = new PolishExpression("age", JudgeSymbol.GT, 18, ValueType.INTEGER);
        var sql = PolishSqlCompiler.compileText(new PolishNotation(expr));
        assertTrue(sql.contains("age"));
        assertTrue(sql.contains(">"));
        assertTrue(sql.contains("18"));
    }

    @Test
    void compileText_tautology() {
        var expr = new PolishExpression("1", JudgeSymbol.EQ, 1L, ValueType.INTEGER);
        var sql = PolishSqlCompiler.compileText(new PolishNotation(expr));
        assertEquals(" 1 = 1 ", sql);
    }

    @Test
    void compileText_likeOperator() {
        var expr = new PolishExpression("name", JudgeSymbol.LIKE, "张", ValueType.STRING);
        var sql = PolishSqlCompiler.compileText(new PolishNotation(expr));
        assertTrue(sql.contains("like"));
        assertTrue(sql.contains("%"));
    }

    @Test
    void constructor_delAtIsNull_rejected() {
        // delAt 已改为哨兵值语义，is null 写法在构造期 fail-fast
        assertThrows(Exception.class,
                () -> new PolishExpression("delAt", JudgeSymbol.IS, null, ValueType.NULL));
    }

    @Test
    void execute_eqMatch_map() throws Exception {
        var expr = new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING);
        assertTrue(expr.execute(Map.of("name", "张三")));
        assertFalse(expr.execute(Map.of("name", "李四")));
    }

    @Test
    void execute_gtMatch_map() throws Exception {
        var expr = new PolishExpression("age", JudgeSymbol.GT, 18, ValueType.INTEGER);
        assertTrue(expr.execute(Map.of("age", 25)));
        assertFalse(expr.execute(Map.of("age", 15)));
    }

    @Test
    void execute_inMatch_map() throws Exception {
        var expr = new PolishExpression("status", JudgeSymbol.IN, List.of(1, 2, 3), ValueType.LIST);
        assertTrue(expr.execute(Map.of("status", 2)));
        assertFalse(expr.execute(Map.of("status", 5)));
    }

    @Test
    void execute_likeMatch_map() throws Exception {
        var expr = new PolishExpression("name", JudgeSymbol.LIKE, "张%", ValueType.STRING);
        assertTrue(expr.execute(Map.of("name", "张三")));
        assertFalse(expr.execute(Map.of("name", "李四")));
    }

    @Test
    void execute_isNull_map() throws Exception {
        var expr = new PolishExpression("name", JudgeSymbol.IS, null, ValueType.NULL);
        var nullMap = new java.util.HashMap<String, Object>();
        nullMap.put("name", null);
        assertTrue(expr.execute(nullMap));
        assertFalse(expr.execute(Map.of("name", "张三")));
    }

    @Test
    void execute_isNotNull_map() throws Exception {
        var expr = new PolishExpression("name", JudgeSymbol.IS_NOT, null, ValueType.NULL);
        assertTrue(expr.execute(Map.of("name", "张三")));
        var nullMap = new java.util.HashMap<String, Object>();
        nullMap.put("name", null);
        assertFalse(expr.execute(nullMap));
    }

    @Test
    void execute_tautology_alwaysTrue() throws Exception {
        var expr = new PolishExpression("1", JudgeSymbol.EQ, 1L, ValueType.INTEGER);
        assertTrue(expr.execute(Map.of()));
    }

    @Test
    void valueText_stringType() {
        var sql = PolishSqlCompiler.valueText(JudgeSymbol.EQ, "hello", ValueType.STRING);
        assertEquals("'hello'", sql);
    }

    @Test
    void valueText_integerType() {
        var sql = PolishSqlCompiler.valueText(JudgeSymbol.EQ, 42, ValueType.INTEGER);
        assertEquals("42", sql);
    }

    @Test
    void valueText_listWithQuotation() {
        var sql = PolishSqlCompiler.valueText(JudgeSymbol.IN, List.of("a", "b"), ValueType.LIST_WITH_QUOTATION);
        assertTrue(sql.contains("'a'"));
        assertTrue(sql.contains("'b'"));
    }

    @Test
    void valueText_emptyList() {
        var sql = PolishSqlCompiler.valueText(JudgeSymbol.IN, List.of(), ValueType.LIST);
        assertTrue(sql.contains("null"));
    }

    @Test
    void replaceHolder_shouldUpdateValue() {
        var expr = new PolishExpression("name", JudgeSymbol.EQ, "placeholder", ValueType.PLACEHOLDER);
        expr.replaceHolder("实际值");
        assertEquals("实际值", expr.getValue());
    }
}
