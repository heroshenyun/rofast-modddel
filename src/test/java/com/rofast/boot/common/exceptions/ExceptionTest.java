package com.rofast.boot.common.exceptions;

import com.rofast.boot.common.result.ModddelError;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ExceptionTest {

    @Test
    void baseException_withIModddelError() {
        var ex = new BaseException(ModddelError.NOT_FOUND, "找不到");
        assertEquals(ModddelError.NOT_FOUND.code(), ex.getErrorCode());
        assertEquals("找不到", ex.getMessage());
    }

    @Test
    void baseException_withIntCode() {
        var ex = new BaseException(999, "自定义");
        assertEquals(999, ex.getErrorCode());
        assertEquals("自定义", ex.getMessage());
    }

    @Test
    void businessException_defaultErrorCode() {
        var ex = new BusinessException("业务错误");
        assertEquals(ModddelError.SYSTEM_ERROR.code(), ex.getErrorCode());
        assertEquals("业务错误", ex.getMessage());
    }

    @Test
    void businessException_customErrorCode() {
        var ex = new BusinessException(ModddelError.FORBIDDEN, "权限不足");
        assertEquals(ModddelError.FORBIDDEN.code(), ex.getErrorCode());
    }

    @Test
    void systemException() {
        var ex = new SystemException("系统崩了");
        assertEquals(ModddelError.SYSTEM_ERROR.code(), ex.getErrorCode());
        assertEquals("系统崩了", ex.getMessage());
    }

    @Test
    void codingException() {
        var ex = new CodingException("空指针");
        assertEquals(ModddelError.CODING_ERROR.code(), ex.getErrorCode());
    }

    @Test
    void configException() {
        var ex = new ConfigException("配置缺失");
        assertEquals(ModddelError.CONFIG_ERROR.code(), ex.getErrorCode());
    }

    @Test
    void notFoundException() {
        var ex = new NotFoundException("用户不存在");
        assertEquals(ModddelError.NOT_FOUND.code(), ex.getErrorCode());
    }

    @Test
    void operationDisallowedException() {
        var ex = new OperationDisallowedException("不允许删除");
        assertEquals(ModddelError.OPERATION_NOT_ALLOWED.code(), ex.getErrorCode());
    }

    @Test
    void paramDisallowedException() {
        var ex = new ParamDisallowedException("参数格式错误");
        assertEquals(ModddelError.PARAM_INVALID.code(), ex.getErrorCode());
    }

    @Test
    void paramLackException() {
        var ex = new ParamLackException("缺少必填参数");
        assertEquals(ModddelError.PARAM_LACK.code(), ex.getErrorCode());
    }

    @Test
    void resourceExistsException() {
        var ex = new ResourceExistsException("已存在");
        assertEquals(ModddelError.RESOURCE_EXISTS.code(), ex.getErrorCode());
    }

    @Test
    void tooManyDataException() {
        var ex = new TooManyDataException("数据过多");
        assertEquals(ModddelError.TOO_MANY_DATA.code(), ex.getErrorCode());
    }

    @Test
    void unsupportedFieldException() {
        var ex = new UnsupportedFieldException("不支持VectorField");
        assertEquals(ModddelError.UNSUPPORTED_FIELD.code(), ex.getErrorCode());
    }

    @Test
    void unsupportedMethodException() {
        var ex = new UnsupportedMethodException("不支持DELETE");
        assertEquals(ModddelError.UNSUPPORTED_METHOD.code(), ex.getErrorCode());
    }

    @Test
    void allExceptions_shouldBeRuntimeException() {
        assertTrue(RuntimeException.class.isAssignableFrom(BaseException.class));
        assertTrue(BaseException.class.isAssignableFrom(BusinessException.class));
        assertTrue(BaseException.class.isAssignableFrom(SystemException.class));
        assertTrue(BaseException.class.isAssignableFrom(CodingException.class));
        assertTrue(BaseException.class.isAssignableFrom(ConfigException.class));
        assertTrue(BaseException.class.isAssignableFrom(NotFoundException.class));
        assertTrue(BaseException.class.isAssignableFrom(OperationDisallowedException.class));
        assertTrue(BaseException.class.isAssignableFrom(ParamDisallowedException.class));
        assertTrue(BaseException.class.isAssignableFrom(ParamLackException.class));
        assertTrue(BaseException.class.isAssignableFrom(ResourceExistsException.class));
        assertTrue(BaseException.class.isAssignableFrom(TooManyDataException.class));
        assertTrue(BaseException.class.isAssignableFrom(UnsupportedFieldException.class));
        assertTrue(BaseException.class.isAssignableFrom(UnsupportedMethodException.class));
    }
}
