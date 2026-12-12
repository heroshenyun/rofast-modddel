package com.rofast.boot.tools;


import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ToolsTest {

    // ==================== kebabToCamel ====================

    @Test
    void kebabToCamel_normal() {
        assertEquals("userPrivilege", Tools.kebabToCamel("user-privilege"));
    }

    @Test
    void kebabToCamel_multipleDashes() {
        assertEquals("myLongVariableName", Tools.kebabToCamel("my-long-variable-name"));
    }

    @Test
    void kebabToCamel_noDash() {
        assertEquals("hello", Tools.kebabToCamel("hello"));
    }

    @Test
    void kebabToCamel_null() {
        assertNull(Tools.kebabToCamel(null));
    }

    // ==================== camelToKebab ====================

    @Test
    void camelToKebab_normal() {
        assertEquals("user-privilege", Tools.camelToKebab("userPrivilege"));
    }

    @Test
    void camelToKebab_multipleUpperCase() {
        assertEquals("my-long-name", Tools.camelToKebab("myLongName"));
    }

    @Test
    void camelToKebab_noUpperCase() {
        assertEquals("hello", Tools.camelToKebab("hello"));
    }

    @Test
    void camelToKebab_null() {
        assertNull(Tools.camelToKebab(null));
    }

    @Test
    void camelToKebab_firstCharUpper() {
        assertEquals("hello-world", Tools.camelToKebab("HelloWorld"));
    }

    // ==================== isEmpty ====================

    @Test
    void isEmpty_null() {
        assertTrue(Tools.isEmpty(null));
    }

    @Test
    void isEmpty_emptyString() {
        assertTrue(Tools.isEmpty(""));
        assertTrue(Tools.isEmpty("   "));
    }

    @Test
    void isEmpty_nonEmptyString() {
        assertFalse(Tools.isEmpty("abc"));
    }

    @Test
    void isEmpty_emptyCollection() {
        assertTrue(Tools.isEmpty(List.of()));
        assertTrue(Tools.isEmpty(new ArrayList<>()));
    }

    @Test
    void isEmpty_nonEmptyCollection() {
        assertFalse(Tools.isEmpty(List.of("a")));
    }

    @Test
    void isEmpty_emptyMap() {
        assertTrue(Tools.isEmpty(Map.of()));
    }

    @Test
    void isEmpty_nonEmptyMap() {
        assertFalse(Tools.isEmpty(Map.of("k", "v")));
    }

    @Test
    void isEmpty_numberIsNotEmpty() {
        assertFalse(Tools.isEmpty(0));
        assertFalse(Tools.isEmpty(100));
    }

    // ==================== anyEmpty ====================

    @Test
    void anyEmpty_oneNull() {
        assertTrue(Tools.anyEmpty("a", null, "b"));
    }

    @Test
    void anyEmpty_allPresent() {
        assertFalse(Tools.anyEmpty("a", "b", 1));
    }

    @Test
    void anyEmpty_emptyStringInMiddle() {
        assertTrue(Tools.anyEmpty("a", "", "b"));
    }

    // ==================== eq ====================

    @Test
    void eq_bothNull() {
        assertTrue(Tools.eq(null, (Object) null));
    }

    @Test
    void eq_sameValue() {
        assertTrue(Tools.eq("abc", "abc"));
    }

    @Test
    void eq_toStringMatch() {
        assertTrue(Tools.eq(123, "123"));
    }

    @Test
    void eq_noMatch() {
        assertFalse(Tools.eq("abc", "def", "ghi"));
    }

    @Test
    void eq_multipleValues_oneMatch() {
        assertTrue(Tools.eq("b", "a", "b", "c"));
    }

    @Test
    void eq_nullParamWithNonNullValues() {
        assertFalse(Tools.eq(null, "a", "b"));
    }

    // ==================== toBoolean ====================

    @Test
    void toBoolean_null() {
        assertNull(Tools.toBoolean(null));
    }

    @Test
    void toBoolean_booleanObject() {
        assertEquals(true, Tools.toBoolean(true));
        assertEquals(false, Tools.toBoolean(false));
    }

    @Test
    void toBoolean_string() {
        assertEquals(true, Tools.toBoolean("true"));
        assertEquals(false, Tools.toBoolean("false"));
    }

    @Test
    void toBoolean_withDefault_null() {
        assertEquals(true, Tools.toBoolean(null, true));
    }

    @Test
    void toBoolean_withDefault_notNull() {
        assertEquals(false, Tools.toBoolean("false", true));
    }

    // ==================== toDouble ====================

    @Test
    void toDouble_null() {
        assertNull(Tools.toDouble(null));
    }

    @Test
    void toDouble_number() {
        assertEquals(3.14, Tools.toDouble(3.14));
        assertEquals(10.0, Tools.toDouble(10));
    }

    @Test
    void toDouble_string() {
        assertEquals(1.5, Tools.toDouble("1.5"));
    }

    @Test
    void toDouble_withDefault_null() {
        assertEquals(0.0, Tools.toDouble(null, 0.0));
    }

    @Test
    void toDouble_withFormattedString() {
        assertEquals(1234.56, Tools.toDouble("1,234.56"));
    }

    // ==================== toBigDecimal ====================

    @Test
    void toBigDecimal_null() {
        assertNull(Tools.toBigDecimal(null, null));
    }

    @Test
    void toBigDecimal_double() {
        assertEquals(BigDecimal.valueOf(3.14), Tools.toBigDecimal(3.14, null));
    }

    @Test
    void toBigDecimal_integer() {
        assertEquals(BigDecimal.valueOf(42), Tools.toBigDecimal(42, null));
    }

    @Test
    void toBigDecimal_long() {
        assertEquals(BigDecimal.valueOf(100L), Tools.toBigDecimal(100L, null));
    }

    @Test
    void toBigDecimal_string() {
        assertEquals(new BigDecimal("99.99"), Tools.toBigDecimal("99.99", null));
    }

    @Test
    void toBigDecimal_withDefault() {
        assertEquals(BigDecimal.ZERO, Tools.toBigDecimal(null, BigDecimal.ZERO));
    }

    // ==================== toInteger ====================

    @Test
    void toInteger_null() {
        assertNull(Tools.toInteger(null));
    }

    @Test
    void toInteger_number() {
        assertEquals(42, Tools.toInteger(42));
        assertEquals(3, Tools.toInteger(3.9));
    }

    @Test
    void toInteger_string() {
        assertEquals(100, Tools.toInteger("100"));
    }

    @Test
    void toInteger_withDefault() {
        assertEquals(0, Tools.toInteger(null, 0));
    }

    // ==================== toLong ====================

    @Test
    void toLong_null() {
        assertNull(Tools.toLong(null));
    }

    @Test
    void toLong_number() {
        assertEquals(100L, Tools.toLong(100));
        assertEquals(200L, Tools.toLong(200L));
    }

    @Test
    void toLong_string() {
        assertEquals(300L, Tools.toLong("300"));
    }

    @Test
    void toLong_withDefault() {
        assertEquals(0L, Tools.toLong(null, 0L));
    }

    // ==================== toString ====================

    @Test
    void toString_null() {
        assertNull(Tools.toString(null));
    }

    @Test
    void toString_string() {
        assertEquals("hello", Tools.toString("hello"));
    }

    @Test
    void toString_localDateTime() {
        var dt = LocalDateTime.of(2025, 1, 15, 10, 30, 45, 123_000_000);
        var result = Tools.toString(dt);
        assertTrue(result.startsWith("2025-01-15T10:30:45.123"));
    }

    @Test
    void toString_object() {
        assertEquals("42", Tools.toString(42));
    }

    @Test
    void toString_withDefault_null() {
        assertEquals("default", Tools.toString(null, "default"));
    }

    // ==================== like ====================

    @Test
    void like_exactStart() {
        assertTrue(Tools.like("123456", "123"));
    }

    @Test
    void like_exactStart_noMatch() {
        assertFalse(Tools.like("123456", "456"));
    }

    @Test
    void like_endWith() {
        assertTrue(Tools.like("123456", "%456"));
    }

    @Test
    void like_contains() {
        assertTrue(Tools.like("123456", "%345%"));
    }

    @Test
    void like_startWith_percent() {
        assertTrue(Tools.like("123456", "123%"));
    }

    // ==================== subStr ====================

    @Test
    void subStr_normal() {
        assertEquals("hel", Tools.subStr("hello", 3));
    }

    @Test
    void subStr_lengthExceeds() {
        assertEquals("hi", Tools.subStr("hi", 10));
    }

    @Test
    void subStr_null() {
        assertNull(Tools.subStr(null, 3));
    }

    // ==================== indexOf ====================

    @Test
    void indexOf_found() {
        assertEquals(1, Tools.indexOf(new String[]{"a", "b", "c"}, "b"));
    }

    @Test
    void indexOf_notFound() {
        assertEquals(-1, Tools.indexOf(new String[]{"a", "b"}, "z"));
    }

    // ==================== now ====================

    @Test
    void now_shouldReturnIsoFormat() {
        var now = Tools.now();
        assertNotNull(now);
        assertTrue(now.contains("T"));
    }

    // ==================== toTime ====================

    @Test
    void toTime_knownTimestamp() {
        var ldt = Tools.toTime(0L);
        assertNotNull(ldt);
    }

    @Test
    void toTime_currentTimestamp() {
        var before = System.currentTimeMillis();
        var ldt = Tools.toTime(before);
        assertNotNull(ldt);
    }
}
