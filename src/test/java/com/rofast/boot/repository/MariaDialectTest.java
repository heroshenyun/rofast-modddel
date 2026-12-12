package com.rofast.boot.repository;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MariaDB/MySQL 方言文本单测（无数据库依赖）：
 * 值转义、标识符引号、集合包含、分页、时间函数、产品与向量能力判定。
 */
class MariaDialectTest {

    private final MariaDialect dialect = new MariaDialect();

    // ===================== escapeValue =====================

    @Test
    void escapeValue_null() {
        assertEquals("", dialect.escapeValue(null));
    }

    @Test
    void escapeValue_normalString() {
        assertEquals("hello", dialect.escapeValue("hello"));
    }

    @Test
    void escapeValue_singleQuote() {
        assertEquals("it''s", dialect.escapeValue("it's"));
    }

    @Test
    void escapeValue_backslash() {
        assertEquals("path\\\\file", dialect.escapeValue("path\\file"));
    }

    @Test
    void escapeValue_number() {
        assertEquals("42", dialect.escapeValue(42));
    }

    @Test
    void escapeValue_mixedSpecialChars() {
        assertEquals("a''b\\\\c", dialect.escapeValue("a'b\\c"));
    }

    // ===================== SQL 片段 =====================

    @Test
    void quote_backtick() {
        assertEquals("`del_at`", dialect.quote("del_at"));
    }

    @Test
    void findInSetExpr_format() {
        assertEquals("FIND_IN_SET(?, `path`) > 0", dialect.findInSetExpr("?", "`path`"));
    }

    @Test
    void pageClause_limitOffset() {
        assertEquals("limit 20, 10", dialect.pageClause(20, 10));
    }

    @Test
    void nowExpr_precision() {
        assertEquals("NOW()", dialect.nowExpr(0));
        assertEquals("NOW(3)", dialect.nowExpr(3));
    }

    @Test
    void tableExistsSql_escapesTable() {
        assertEquals("show tables like 't_user';", dialect.tableExistsSql("t_user"));
    }

    // ===================== 产品与向量能力 =====================

    @Test
    void supportsVector_mariaOrUndetected() {
        assertTrue(dialect.supportsVector("MariaDB"));
        assertTrue(dialect.supportsVector(null));
        assertFalse(dialect.supportsVector("MySQL"));
    }

    @Test
    void validateProduct_mysqlFamilyPassed() {
        assertDoesNotThrow(() -> dialect.validateProduct("MariaDB"));
        assertDoesNotThrow(() -> dialect.validateProduct("MySQL"));
    }
}