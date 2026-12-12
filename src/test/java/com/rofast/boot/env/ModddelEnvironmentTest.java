package com.rofast.boot.env;

import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.test.ModddelTestSupport;
import com.rofast.boot.zoneForTest.SimpleAddress;
import com.rofast.boot.zoneForTest.Student;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

class ModddelEnvironmentTest extends ModddelTestSupport {

    @BeforeEach
    void setUp() {
        initEmptySpringContext();
        clearEnvState();
        env = new ModddelEnvironment();
    }

    @AfterEach
    void tearDown() {
        clearEnvState();
        destroySpringContext();
    }

    // ==================== register ====================

    @Test
    void register_domainEntity_shouldSucceed() {
        registerModel(Student.class);
        assertTrue(ModddelEnvironment.hasRegister("student"));
        assertTrue(ModddelEnvironment.hasRegister(Student.class));
    }

    @Test
    void register_shouldParseFieldMetadata() {
        registerModel(Student.class);
        var define = ModddelEnvironment.gainModel("student");
        assertNotNull(define);
        assertEquals("学生", define.getModelName());
        assertEquals("student", define.getModelCode());
        assertEquals("t_student", define.getTable());
        assertEquals("ENTITY", define.getType());
        assertEquals("DB", define.getStorage());
        assertTrue(define.getLogicDelete());
    }

    @Test
    void register_shouldParseAllFieldTypes() {
        registerModel(Student.class);
        var define = ModddelEnvironment.gainModel("student");
        assertNotNull(define.getFieldMap().get("id"));
        assertNotNull(define.getFieldMap().get("name"));
        assertNotNull(define.getFieldMap().get("age"));
        assertNotNull(define.getFieldMap().get("man"));
        assertNotNull(define.getFieldMap().get("height"));
        assertNotNull(define.getFieldMap().get("stage"));
        assertTrue(define.getDefaultFields().contains("id"));
        assertTrue(define.getDefaultFields().contains("name"));
    }

    @Test
    void register_shouldParseSelectionField() {
        registerModel(Student.class);
        var stageField = ModddelEnvironment.gainModel("student").getFieldMap().get("stage");
        assertNotNull(stageField);
        assertTrue(stageField.getHasSelection());
        assertEquals(3, stageField.getSelections().size());
    }

    @Test
    void register_treeDbModddel_shouldHaveTreeAndAuditFields() {
        registerModel(Student.class);
        var define = ModddelEnvironment.gainModel("student");
        assertNotNull(define.getFieldMap().get("parentId"));
        assertNotNull(define.getFieldMap().get("path"));
        assertNotNull(define.getFieldMap().get("parent"));
        assertNotNull(define.getFieldMap().get("children"));
        assertNotNull(define.getFieldMap().get("crtId"));
        assertNotNull(define.getFieldMap().get("crtAt"));
        assertNotNull(define.getFieldMap().get("delAt"));
    }

    @Test
    void register_valueObject_shouldSucceed() {
        registerModel(SimpleAddress.class);
        var define = ModddelEnvironment.gainModel("simple-address");
        assertNotNull(define);
        assertEquals("地址", define.getModelName());
        assertEquals("VALUE_OBJECT", define.getType());
        assertEquals("NONE", define.getStorage());
    }

    @Test
    void register_duplicateCode_shouldThrow() {
        registerModel(Student.class);
        assertThrows(ConfigException.class, () -> registerModel(Student.class));
    }

    @Test
    void register_noAnnotation_shouldThrow() {
        Class rawType = String.class;
        assertThrows(Exception.class, () -> registerModel(rawType));
    }

    // ==================== getModelCode ====================

    @Test
    void getModelCode_domainEntity() {
        assertEquals("student", ModddelEnvironment.getModelCode(Student.class));
    }

    @Test
    void getModelCode_valueObject() {
        assertEquals("simple-address", ModddelEnvironment.getModelCode(SimpleAddress.class));
    }

    @Test
    void getModelCode_noAnnotation_shouldThrow() {
        assertThrows(ConfigException.class, () -> ModddelEnvironment.getModelCode(String.class));
    }

    // ==================== gainModel / gainAll / hasRegister ====================

    @Test
    void gainModel_registered() {
        registerModel(Student.class);
        assertNotNull(ModddelEnvironment.gainModel("student"));
    }

    @Test
    void gainModel_notRegistered_returnsNull() {
        assertNull(ModddelEnvironment.gainModel("nonexistent"));
    }

    @Test
    void gainAll_shouldReturnAllRegistered() {
        registerModel(Student.class);
        registerModel(SimpleAddress.class);
        assertTrue(ModddelEnvironment.gainAll().size() >= 2);
    }

    @Test
    void hasRegister_byClass() {
        registerModel(Student.class);
        assertTrue(ModddelEnvironment.hasRegister(Student.class));
        assertFalse(ModddelEnvironment.hasRegister(SimpleAddress.class));
    }

    // ==================== env ====================

    @Test
    void env_byClass_shouldReturnInstance() {
        registerModel(Student.class);
        var instance = env.env(Student.class);
        assertNotNull(instance);
        assertInstanceOf(Student.class, instance);
    }

    @Test
    void env_byModelCode_shouldReturnInstance() {
        registerModel(Student.class);
        var instance = env.env("student");
        assertNotNull(instance);
        assertInstanceOf(Student.class, instance);
    }

    @Test
    void env_nonExistent_shouldThrow() {
        assertThrows(SystemException.class, () -> env.env("nonexistent"));
    }

    @Test
    void env_eachCallReturnsNewInstance() {
        registerModel(Student.class);
        var s1 = env.env(Student.class);
        var s2 = env.env(Student.class);
        assertNotSame(s1, s2);
    }

    // ==================== hasReady / markReady ====================

    @Test
    void hasReady_defaultFalse() {
        assertFalse(ModddelEnvironment.hasReady());
    }

    @Test
    void markReady_shouldSetTrue() {
        env.markReady();
        assertTrue(ModddelEnvironment.hasReady());
    }

    // ==================== freezeAll ====================

    @Test
    void freezeAll_shouldMakeFieldMapImmutable() {
        registerModel(Student.class);
        env.freezeAll();
        var define = ModddelEnvironment.gainModel("student");
        assertThrows(UnsupportedOperationException.class,
                () -> define.getFieldMap().put("newField", null));
    }
}
