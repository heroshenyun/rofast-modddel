package com.rofast.boot.env;

import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.test.ModddelTestSupport;
import com.rofast.boot.zoneForTest.Student;
import com.rofast.boot.zoneForTest.dontscan.School;
import org.junit.jupiter.api.*;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ModddelSelfCheckerTest extends ModddelTestSupport {

    @BeforeEach
    void setUp() {
        initEmptySpringContext();
        clearEnvState();
    }

    @AfterEach
    void tearDown() {
        clearEnvState();
        destroySpringContext();
    }

    @Test
    void selfCheck_validStudentModel_shouldPass() {
        registerModel(Student.class);
        assertDoesNotThrow(() -> env.selfCheck());
    }

    @Test
    void selfCheck_multipleValidModels_shouldPass() {
        registerModel(Student.class);
        registerModel(School.class);
        assertDoesNotThrow(() -> env.selfCheck());
    }

    @Test
    void selfCheck_idPrefixConflict_shouldThrow() {
        ModddelDefine d1 = new ModddelDefine();
        d1.setModelCode("model-a");
        d1.setIdFrom(IdSource.DB_SEGMENT.name());
        d1.setIdPrefix("shared");

        ModddelDefine d2 = new ModddelDefine();
        d2.setModelCode("model-b");
        d2.setIdFrom(IdSource.DB_SEGMENT.name());
        d2.setIdPrefix("shared");

        Map<String, ModddelDefine> map = new HashMap<>();
        map.put("model-a", d1);
        map.put("model-b", d2);

        assertThrows(ConfigException.class, () -> ModddelSelfChecker.selfCheck(map));
    }

    @Test
    void selfCheck_idPrefixNoConflict_shouldPass() {
        ModddelDefine d1 = new ModddelDefine();
        d1.setModelCode("model-a");
        d1.setIdFrom(IdSource.DB_SEGMENT.name());
        d1.setIdPrefix("prefix-a");

        ModddelDefine d2 = new ModddelDefine();
        d2.setModelCode("model-b");
        d2.setIdFrom(IdSource.DB_SEGMENT.name());
        d2.setIdPrefix("prefix-b");

        Map<String, ModddelDefine> map = new HashMap<>();
        map.put("model-a", d1);
        map.put("model-b", d2);

        assertDoesNotThrow(() -> ModddelSelfChecker.selfCheck(map));
    }

    @Test
    void selfCheck_externalIdSource_shouldSkipPrefixCheck() {
        ModddelDefine d1 = new ModddelDefine();
        d1.setModelCode("model-a");
        d1.setIdFrom(IdSource.EXTERNAL.name());
        d1.setIdPrefix("shared");

        ModddelDefine d2 = new ModddelDefine();
        d2.setModelCode("model-b");
        d2.setIdFrom(IdSource.SNOWFLAKE.name());
        d2.setIdPrefix("shared");

        Map<String, ModddelDefine> map = new HashMap<>();
        map.put("model-a", d1);
        map.put("model-b", d2);

        assertDoesNotThrow(() -> ModddelSelfChecker.selfCheck(map));
    }
}
