package com.rofast.boot.modddels.data;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.test.ModddelTestSupport;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.zoneForTest.Student;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import java.util.List;

/**
 * 数据规则三件套（行/列/接口访问）测试共享夹具：
 * 注册规则模型与数据准备器到无 Spring 的内存环境，反射开启 DATA_RULE_ENABLED，
 * 预置角色 role1。规则模型自身受守卫保护，不会递归过滤。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
abstract class DataRuleTestSupport extends ModddelTestSupport {

    protected static final String ROLE = "role1";

    @BeforeEach
    void setUpRuleEnv() {
        initEmptySpringContext();
        clearEnvState();
        env = new ModddelEnvironment();
        registerModel(ModddelDataLineRule.class);
        registerModel(ModddelDataColumnRule.class);
        registerModel(ModddelApiAccessRule.class);
        registerModel(ModddelDataPreparer.class);
        registerModel(Student.class);
        setDataRuleEnabled(true);
        ThreadLocalTools.clear();
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_ROLE_ID, ROLE);
    }

    @AfterEach
    void tearDownRuleEnv() {
        setDataRuleEnabled(false);
        setStrictMode(false);
        ThreadLocalTools.clear();
        clearEnvState();
        destroySpringContext();
    }

    protected void setDataRuleEnabled(boolean enabled) {
        resetStaticField("com.rofast.boot.modddels.data.ModddelDataLineRule", "DATA_RULE_ENABLED", enabled);
        resetStaticField("com.rofast.boot.modddels.data.ModddelDataColumnRule", "DATA_RULE_ENABLED", enabled);
        resetStaticField("com.rofast.boot.modddels.data.ModddelApiAccessRule", "DATA_RULE_ENABLED", enabled);
    }

    protected void setStrictMode(boolean strict) {
        resetStaticField("com.rofast.boot.modddels.data.ModddelApiAccessRule", "STRICT_MODE", strict);
    }

    protected ModddelDataLineRule lineRule() {
        return env.env(ModddelDataLineRule.class);
    }

    protected ModddelDataColumnRule columnRule() {
        return env.env(ModddelDataColumnRule.class);
    }

    protected ModddelApiAccessRule accessRule() {
        return env.env(ModddelApiAccessRule.class);
    }

    /** 插入一条行规则：id = modelCode:role1。forbiddenFields 声明了 notEmpty，必须非空。 */
    protected void insertLineRule(String modelCode, String expr, List<String> forbiddenFields) {
        var r = new ModddelDataLineRule();
        r.setId(modelCode + ":" + ROLE);
        r.setExpr(expr);
        r.setForbiddenFields(forbiddenFields);
        lineRule().insert(r);
    }

    /** 插入一条列规则：分类键 lineRuleId = modelCode:role1。 */
    protected void insertColumnRule(String modelCode, String code, String expr,
                                    List<String> queryForbidden, List<String> editAllowed) {
        var r = new ModddelDataColumnRule();
        r.setId(modelCode + ":" + ROLE + ":" + code);
        r.setLineRuleId(modelCode + ":" + ROLE);
        r.setCode(code);
        r.setExpr(expr);
        r.setQueryForbidden(queryForbidden);
        r.setEditAllowed(editAllowed);
        columnRule().insert(r);
    }

    /** 构造一条接口访问规则（id = modelCode:role1），perm 开关沿用字段默认值，调用方按需覆写后 insert。 */
    protected ModddelApiAccessRule newAccessRule(String modelCode) {
        var r = new ModddelApiAccessRule();
        r.setId(modelCode + ":" + ROLE);
        return r;
    }

    /**
     * Student 探针：匿名子类无 @DomainEntity 注解，覆写 gainModelCode 指回 student，
     * env(Class) 定向到夹具中的行规则实例，供静态权限方法使用。
     */
    protected Student studentProbe() {
        return new Student() {
            @Override
            public String gainModelCode() {
                return "student";
            }

            @Override
            public <M extends Modddel> M env(Class<M> clazz) {
                return (M) lineRule();
            }
        };
    }

    protected Student student(String id, String name, Integer age) {
        var s = new Student();
        s.setId(id);
        s.setName(name);
        s.setAge(age);
        return s;
    }
}