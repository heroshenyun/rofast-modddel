package com.rofast.boot.common.result;


import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ResultTest {

    @Test
    void okWithObj_shouldReturnCode0AndData() {
        var result = Result.okWithObj("hello");
        assertEquals(0, result.getCode());
        assertEquals("请求成功", result.getMessage());
        assertEquals("hello", result.getData());
        assertNull(result.getList());
        assertNull(result.getTotal());
    }

    @Test
    void okWithObj_nullData() {
        var result = Result.okWithObj(null);
        assertEquals(0, result.getCode());
        assertNull(result.getData());
    }

    @Test
    void okWithList_shouldReturnCode0AndList() {
        var list = List.of("a", "b", "c");
        var result = Result.okWithList(list);
        assertEquals(0, result.getCode());
        assertEquals("请求成功", result.getMessage());
        assertEquals(3, result.getList().size());
        assertNull(result.getData());
        assertNull(result.getTotal());
    }

    @Test
    void okWithList_emptyList() {
        var result = Result.okWithList(List.of());
        assertEquals(0, result.getCode());
        assertTrue(result.getList().isEmpty());
    }

    @Test
    void okWithPage_shouldReturnCode0ListAndTotal() {
        var list = List.of("x", "y");
        var result = Result.okWithPage(list, 100L);
        assertEquals(0, result.getCode());
        assertEquals("请求成功", result.getMessage());
        assertEquals(2, result.getList().size());
        assertEquals(100L, result.getTotal());
        assertNull(result.getData());
    }

    @Test
    void serverError_shouldReturnSystemErrorCode() {
        var result = Result.serverError("出错了");
        assertEquals(ModddelError.SYSTEM_ERROR.code(), result.getCode());
        assertEquals("出错了", result.getMessage());
        assertNull(result.getData());
        assertNull(result.getList());
    }

    @Test
    void error_shouldReturnCustomCodeAndMessage() {
        var result = Result.error(100003, "参数校验失败");
        assertEquals(100003, result.getCode());
        assertEquals("参数校验失败", result.getMessage());
        assertNull(result.getData());
    }

    @Test
    void setterAndGetter() {
        Result<String> result = new Result<>();
        result.setCode(200);
        result.setMessage("ok");
        result.setData("test");
        result.setTotal(50L);
        result.setList(List.of("a"));

        assertEquals(200, result.getCode());
        assertEquals("ok", result.getMessage());
        assertEquals("test", result.getData());
        assertEquals(50L, result.getTotal());
        assertEquals(1, result.getList().size());
    }
}
