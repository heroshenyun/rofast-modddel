package com.rofast.boot.modddels.data;

import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.tools.ThreadLocalTools;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 接口访问权限规则特征测试：开关守卫、严格模式、
 * 六类请求 permXxx 开关、接口级黑名单二道门。
 */
class ModddelApiAccessRuleTest extends DataRuleTestSupport {

    // ==================== 守卫路径 ====================

    @Test
    void checkAccess_disabled_passes() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        accessRule().insert(r);
        setDataRuleEnabled(false);
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_skipFlagTrue_passes() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        accessRule().insert(r);
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_skipFlagNotTrueString_stillEnforced() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        accessRule().insert(r);
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "1");
        assertThrows(RuntimeException.class, () -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_noRole_nonStrict_passes() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        accessRule().insert(r);
        ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_ROLE_ID);
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_noRole_strict_throws() {
        setStrictMode(true);
        ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_ROLE_ID);
        assertThrows(OperationDisallowedException.class,
                () -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_noRuleConfigured_passes() {
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.POST));
    }

    // ==================== permXxx 开关 ====================

    @Test
    void checkAccess_defaultPerms_getAllowedPostDenied() {
        accessRule().insert(newAccessRule("student"));
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET));
        assertThrows(RuntimeException.class, () -> accessRule().checkAccess("student", RequestMethod.POST));
    }

    @Test
    void checkAccess_allPermsEnabled_allMethodsPass() {
        var r = newAccessRule("student");
        r.setPermPost(true);
        r.setPermPut(true);
        r.setPermDelete(true);
        r.setPermSse(true);
        r.setPermWs(true);
        accessRule().insert(r);
        for (var method : RequestMethod.values()) {
            assertDoesNotThrow(() -> accessRule().checkAccess("student", method), method.name());
        }
    }

    @Test
    void checkAccess_allPermsDisabled_allMethodsDenied() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        accessRule().insert(r);
        for (var method : RequestMethod.values()) {
            assertThrows(RuntimeException.class, () -> accessRule().checkAccess("student", method), method.name());
        }
    }

    // ==================== 接口级黑名单（二道门） ====================

    @Test
    void checkAccess_forbiddenWebApi_hit_throws() {
        var r = newAccessRule("student");
        r.setForbiddenWebApi(List.of("danger-api"));
        accessRule().insert(r);
        var ex = assertThrows(OperationDisallowedException.class,
                () -> accessRule().checkAccess("student", RequestMethod.GET, "danger-api"));
        assertTrue(ex.getMessage().contains("danger-api"));
    }

    @Test
    void checkAccess_forbiddenWebApi_otherApi_passes() {
        var r = newAccessRule("student");
        r.setForbiddenWebApi(List.of("danger-api"));
        accessRule().insert(r);
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET, "safe-api"));
    }

    @Test
    void checkAccess_nullApiName_skipsBlacklist() {
        var r = newAccessRule("student");
        r.setForbiddenWebApi(List.of("danger-api"));
        accessRule().insert(r);
        assertDoesNotThrow(() -> accessRule().checkAccess("student", RequestMethod.GET));
    }

    @Test
    void checkAccess_permDenied_blacklistNotReached() {
        var r = newAccessRule("student");
        r.setPermGet(false);
        r.setForbiddenWebApi(List.of("danger-api"));
        accessRule().insert(r);
        // 第一道门先拒绝，抛的是 permXxx 的 RuntimeException 而非黑名单异常
        var ex = assertThrows(RuntimeException.class,
                () -> accessRule().checkAccess("student", RequestMethod.GET, "danger-api"));
        assertFalse(ex instanceof OperationDisallowedException);
    }
}