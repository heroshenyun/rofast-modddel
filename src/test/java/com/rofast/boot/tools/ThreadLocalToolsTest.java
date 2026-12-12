package com.rofast.boot.tools;


import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThreadLocalToolsTest {

    @AfterEach
    void cleanup() {
        ThreadLocalTools.clear();
    }

    @Test
    void setAndGet() {
        ThreadLocalTools.set("key1", "value1");
        assertEquals("value1", ThreadLocalTools.get("key1"));
    }

    @Test
    void get_nonExistentKey() {
        assertNull(ThreadLocalTools.get("nonexistent"));
    }

    @Test
    void remove() {
        ThreadLocalTools.set("key1", "value1");
        ThreadLocalTools.remove("key1");
        assertNull(ThreadLocalTools.get("key1"));
    }

    @Test
    void clear() {
        ThreadLocalTools.set("a", "1");
        ThreadLocalTools.set("b", "2");
        ThreadLocalTools.clear();
        assertNull(ThreadLocalTools.get("a"));
        assertNull(ThreadLocalTools.get("b"));
    }

    @Test
    void setUserId_getUserId() {
        ThreadLocalTools.setUserId("user-001");
        assertEquals("user-001", ThreadLocalTools.getUserId());
    }

    @Test
    void setUserName_getUserName() {
        ThreadLocalTools.setUserName("张三");
        assertEquals("张三", ThreadLocalTools.getUserName());
    }

    @Test
    void setTntId_getTntId() {
        ThreadLocalTools.setTntId("tnt-001");
        assertEquals("tnt-001", ThreadLocalTools.getTntId());
    }

    @Test
    void setLang_getLang() {
        ThreadLocalTools.setLang("zh-CN");
        assertEquals("zh-CN", ThreadLocalTools.getLang());
    }

    @Test
    void snapshot_and_restore() {
        ThreadLocalTools.setUserId("u1");
        ThreadLocalTools.setUserName("张三");
        var snapshot = ThreadLocalTools.snapshot();

        ThreadLocalTools.clear();
        assertNull(ThreadLocalTools.getUserId());

        ThreadLocalTools.restore(snapshot);
        assertEquals("u1", ThreadLocalTools.getUserId());
        assertEquals("张三", ThreadLocalTools.getUserName());
    }

    @Test
    void snapshot_emptyReturnsEmptyMap() {
        ThreadLocalTools.clearSnapshot();
        var snapshot = ThreadLocalTools.snapshot();
        assertTrue(snapshot.isEmpty());
    }

    @Test
    void getUserType() {
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_USER_TYPE, "admin");
        assertEquals("admin", ThreadLocalTools.getUserType());
    }
}
