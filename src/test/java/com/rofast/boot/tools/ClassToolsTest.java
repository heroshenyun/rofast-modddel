package com.rofast.boot.tools;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ClassToolsTest {

    @Test
    void inPack_exactMatch() {
        assertTrue(ClassTools.inPack("com.rofast.boot.tools", List.of("com.rofast.boot.tools")));
    }

    @Test
    void inPack_subPackage() {
        assertTrue(ClassTools.inPack("com.rofast.boot.tools.sub", List.of("com.rofast.boot.tools")));
    }

    @Test
    void inPack_noMatch() {
        assertFalse(ClassTools.inPack("com.example", List.of("com.rofast.boot")));
    }

    @Test
    void inPack_emptyList() {
        assertFalse(ClassTools.inPack("com.rofast.boot", List.of()));
    }

    @Test
    void inPack_multiplePacks() {
        assertTrue(ClassTools.inPack("com.example.service", List.of("io.modddel", "com.example")));
    }

    @Test
    void loadClass_existingClass() {
        var clazz = ClassTools.loadClass("java.lang.String", false);
        assertEquals(String.class, clazz);
    }

    @Test
    void loadClass_nonExistentClass_throws() {
        assertThrows(RuntimeException.class, () ->
                ClassTools.loadClass("com.nonexistent.FakeClass", false));
    }

    @Test
    void getClassLoader_shouldReturnNonNull() {
        assertNotNull(ClassTools.getClassLoader());
    }
}
