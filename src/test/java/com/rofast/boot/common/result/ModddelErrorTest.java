package com.rofast.boot.common.result;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ModddelErrorTest {

    @Test
    void ok_shouldHaveCode0() {
        assertEquals(0, ModddelError.OK.code());
        assertEquals("请求成功", ModddelError.OK.msg());
    }

    @Test
    void systemError_shouldHaveCorrectCode() {
        assertEquals(100001, ModddelError.SYSTEM_ERROR.code());
        assertEquals("系统异常", ModddelError.SYSTEM_ERROR.msg());
    }

    @Test
    void allErrors_shouldImplementIModddelError() {
        for (var error : ModddelError.values()) {
            assertNotNull(error.msg());
            assertFalse(error.msg().isEmpty());
            assertTrue(error.code() >= 0);
        }
    }

    @Test
    void errorCodes_shouldBeUnique() {
        var codes = new java.util.HashSet<Integer>();
        for (var error : ModddelError.values()) {
            assertTrue(codes.add(error.code()), "重复的错误码: " + error.code() + " (" + error.name() + ")");
        }
    }

    @Test
    void valueOf_shouldWork() {
        assertEquals(ModddelError.OK, ModddelError.valueOf("OK"));
        assertEquals(ModddelError.NOT_FOUND, ModddelError.valueOf("NOT_FOUND"));
    }

    @Test
    void modddelErrorDTO_from_shouldConvert() {
        var dto = ModddelErrorDTO.from(ModddelError.PARAM_LACK);
        assertEquals(100002, dto.getCode());
        assertEquals("参数不足", dto.getMsg());
    }

    @Test
    void modddelErrorDTO_allArgsConstructor() {
        var dto = new ModddelErrorDTO(999, "自定义错误");
        assertEquals(999, dto.getCode());
        assertEquals("自定义错误", dto.getMsg());
    }

    @Test
    void modddelErrorDTO_setters() {
        var dto = new ModddelErrorDTO();
        dto.setCode(100);
        dto.setMsg("test");
        assertEquals(100, dto.getCode());
        assertEquals("test", dto.getMsg());
    }
}
