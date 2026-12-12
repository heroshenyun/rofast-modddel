package com.rofast.boot.polish;

import com.rofast.boot.polish.support.JudgeSymbol;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JudgeSymbolTest {

    @Test
    void sqlSymbol_eq() {
        assertEquals(" = ", JudgeSymbol.sqlSymbol(JudgeSymbol.EQ));
    }

    @Test
    void sqlSymbol_notEq() {
        assertEquals(" != ", JudgeSymbol.sqlSymbol(JudgeSymbol.NOT_EQ));
    }

    @Test
    void sqlSymbol_gt() {
        assertEquals(" > ", JudgeSymbol.sqlSymbol(JudgeSymbol.GT));
    }

    @Test
    void sqlSymbol_gte() {
        assertEquals(" >= ", JudgeSymbol.sqlSymbol(JudgeSymbol.GTE));
    }

    @Test
    void sqlSymbol_lt() {
        assertEquals(" < ", JudgeSymbol.sqlSymbol(JudgeSymbol.LT));
    }

    @Test
    void sqlSymbol_lte() {
        assertEquals(" <= ", JudgeSymbol.sqlSymbol(JudgeSymbol.LTE));
    }

    @Test
    void sqlSymbol_like() {
        assertEquals(" like ", JudgeSymbol.sqlSymbol(JudgeSymbol.LIKE));
    }

    @Test
    void sqlSymbol_notLike() {
        assertEquals(" not like ", JudgeSymbol.sqlSymbol(JudgeSymbol.NOT_LIKE));
    }

    @Test
    void sqlSymbol_in() {
        assertEquals(" in ", JudgeSymbol.sqlSymbol(JudgeSymbol.IN));
    }

    @Test
    void sqlSymbol_notIn() {
        assertEquals(" not in ", JudgeSymbol.sqlSymbol(JudgeSymbol.NOT_IN));
    }

    @Test
    void sqlSymbol_is() {
        assertEquals(" is ", JudgeSymbol.sqlSymbol(JudgeSymbol.IS));
    }

    @Test
    void sqlSymbol_isNot() {
        assertEquals(" is not ", JudgeSymbol.sqlSymbol(JudgeSymbol.IS_NOT));
    }

    @Test
    void sqlSymbol_similar() {
        assertEquals(" = ", JudgeSymbol.sqlSymbol(JudgeSymbol.SIMILAR));
    }

    @Test
    void allValues_shouldHaveSqlMapping() {
        for (var symbol : JudgeSymbol.values()) {
            assertNotNull(JudgeSymbol.sqlSymbol(symbol));
        }
    }
}
