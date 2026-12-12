package com.rofast.boot.modddels.data;

import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.zoneForTest.Student;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 行级数据规则特征测试：getDataFilter 占位符替换、守卫路径、
 * 禁用字段裁剪（结果/参数/查询字段）、applyDataFilter 装配、写权限与后置过滤。
 */
class ModddelDataLineRuleTest extends DataRuleTestSupport {

    // ==================== getDataFilter 守卫路径 ====================

    @Test
    void getDataFilter_disabled_returnsNull() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        setDataRuleEnabled(false);
        assertNull(lineRule().getDataFilter("student"));
    }

    @Test
    void getDataFilter_noRole_returnsNull() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_ROLE_ID);
        assertNull(lineRule().getDataFilter("student"));
    }

    @Test
    void getDataFilter_skipFlag_returnsNull() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        assertNull(lineRule().getDataFilter("student"));
    }

    @Test
    void getDataFilter_ruleModelCodes_guarded() {
        assertNull(lineRule().getDataFilter("modddel-data-line-rule"));
        assertNull(lineRule().getDataFilter("modddel-data-access-rule"));
        assertNull(lineRule().getDataFilter("modddel-data-column-rule"));
    }

    @Test
    void getDataFilter_noRuleConfigured_returnsNull() {
        assertNull(lineRule().getDataFilter("student"));
    }

    // ==================== 占位符替换 ====================

    @Test
    void getDataFilter_plainExpr_parsed() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var notation = lineRule().getDataFilter("student");
        assertNotNull(notation);
        assertEquals(18, ((Number) notation.getField("age", JudgeSymbol.GT)).intValue());
    }

    @Test
    void getDataFilter_userIdPlaceholder_quoted() {
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_USER_ID, "u100");
        insertLineRule("student", "(crtId eq '${userId}')", List.of("height"));
        var notation = lineRule().getDataFilter("student");
        assertEquals("u100", notation.getField("crtId", JudgeSymbol.EQ));
    }

    @Test
    void getDataFilter_numericPlaceholder_unquoted() {
        ThreadLocalTools.set("minAge", "18");
        insertLineRule("student", "(age gt ${minAge})", List.of("height"));
        var notation = lineRule().getDataFilter("student");
        assertEquals(18, ((Number) notation.getField("age", JudgeSymbol.GT)).intValue());
    }

    @Test
    void getDataFilter_missingPlaceholder_eqNull_throwsAtParse() {
        // 现状锁定：占位符缺失替换为 null 后，EQ 接 null 在解析期 fail-fast
        insertLineRule("student", "(name eq '${orgCode}')", List.of("height"));
        assertThrows(ParamDisallowedException.class, () -> lineRule().getDataFilter("student"));
    }

    @Test
    void getDataFilter_singleQuoteInValue_roundTripsToRaw() {
        // 修复验证：占位符值按 Polish 反斜杠转义，PolishReader 精确反解，含单引号的用户值可正确命中
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_USER_ID, "O'Brien");
        insertLineRule("student", "(name eq '${userId}')", List.of("height"));
        var notation = lineRule().getDataFilter("student");
        assertEquals("O'Brien", notation.getField("name", JudgeSymbol.EQ));
    }

    // ==================== getForbiddenFields ====================

    @Test
    void getForbiddenFields_configured_returnsList() {
        insertLineRule("student", "(age gt 18)", List.of("height", "man"));
        assertEquals(List.of("height", "man"), lineRule().getForbiddenFields("student"));
    }

    @Test
    void getForbiddenFields_disabled_returnsEmpty() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        setDataRuleEnabled(false);
        assertEquals(List.of(), lineRule().getForbiddenFields("student"));
    }

    // ==================== 禁用字段裁剪（静态方法） ====================

    @Test
    void stripResults_static_nullsForbiddenField() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var s = student("s1", "张三", 20);
        s.setHeight(1.75);
        ModddelDataLineRule.stripForbiddenFieldsFromResults(studentProbe(), List.of(s));
        assertNull(s.getHeight());
        assertEquals("张三", s.getName());
    }

    @Test
    void stripParams_static_clearsValueAndSetNull() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var s = student("s1", "张三", 20);
        s.setHeight(1.75);
        s.set_setNull(new ArrayList<>(List.of("height", "age")));
        ModddelDataLineRule.stripForbiddenFieldsFromParams(studentProbe(), List.of(s));
        assertNull(s.getHeight());
        assertEquals(List.of("age"), s.get_setNull());
    }

    @Test
    void stripFields_static_removesFromPolishFields() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var fields = new PolishFields("name,height,age");
        ModddelDataLineRule.stripForbiddenFieldsFromFields(studentProbe(), fields);
        assertFalse(fields.getDirectFieldList().contains("height"));
        assertTrue(fields.getDirectFieldList().contains("name"));
    }

    @Test
    void stripResults_skipFlag_untouched() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        var s = student("s1", "张三", 20);
        s.setHeight(1.75);
        ModddelDataLineRule.stripForbiddenFieldsFromResults(studentProbe(), List.of(s));
        assertEquals(1.75, s.getHeight());
    }

    // ==================== applyDataFilter 装配 ====================

    @Test
    void applyDataFilter_tntIdInQuery_throws() {
        var notation = new PolishNotation("(tntId eq 't1')");
        assertThrows(ParamDisallowedException.class,
                () -> ModddelDataLineRule.applyDataFilter(studentProbe(), notation));
    }

    @Test
    void applyDataFilter_appendsRuleAndDelAtSentinel() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var notation = ModddelDataLineRule.applyDataFilter(studentProbe(), new PolishNotation("(name eq '张三')"));
        assertTrue(notation.containsField("age"));
        assertTrue(notation.containsField("delAt"));
        assertEquals(Tools.NOT_DEL_STR, notation.getField("delAt", JudgeSymbol.EQ));

        // Map 与 POJO 两种内存求值路径均验证（execute 已沿类层级解析继承字段 delAt 的 getter）
        assertTrue(notation.test(java.util.Map.of("name", "张三", "age", 20, "delAt", Tools.NOT_DEL_STR)));
        assertFalse(notation.test(java.util.Map.of("name", "李四", "age", 20, "delAt", Tools.NOT_DEL_STR)));
        assertFalse(notation.test(java.util.Map.of("name", "张三", "age", 10, "delAt", Tools.NOT_DEL_STR)));
        assertFalse(notation.test(java.util.Map.of("name", "张三", "age", 20, "delAt", "2020-01-01 00:00:00.000")));
    }

    @Test
    void execute_inheritedGetter_evaluatesOnPojo() {
        // ③ 回归：delAt getter 继承自 DbModddel，execute 沿类层级查找，
        // 对 POJO 的继承字段内存求值不再抛 NoSuchMethodException
        var s = student("s1", "张三", 20);
        s.setDelAt(Tools.NOT_DEL_TIME);
        var notation = new PolishNotation("(delAt eq '" + Tools.NOT_DEL_TIME + "')");
        assertTrue(notation.test(s));
        s.setDelAt(java.time.LocalDateTime.of(2020, 1, 1, 0, 0));
        assertFalse(notation.test(s));
    }

    @Test
    void applyDataFilter_noRule_delAtStillAdded() {
        var notation = ModddelDataLineRule.applyDataFilter(studentProbe(), null);
        assertNotNull(notation);
        assertTrue(notation.containsField("delAt"));
        assertTrue(notation.test(java.util.Map.of("delAt", Tools.NOT_DEL_STR)));
        assertFalse(notation.test(java.util.Map.of("delAt", "2020-01-01 00:00:00.000")));
    }

    @Test
    void applyDataFilter_disabled_noRuleButDelAtKept() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        setDataRuleEnabled(false);
        var notation = ModddelDataLineRule.applyDataFilter(studentProbe(), new PolishNotation("(name eq '张三')"));
        assertFalse(notation.containsField("age"));
        assertTrue(notation.containsField("delAt"));
    }

    // ==================== checkWritePermission ====================

    private Student writeProbe(List<String> accessibleIds) {
        return new Student() {
            @Override
            public String gainModelCode() {
                return "student";
            }

            @Override
            public <M extends Modddel> M env(Class<M> clazz) {
                return (M) lineRule();
            }

            @Override
            public List<Student> selectByIds(List<String> ids, String fields) {
                return accessibleIds.stream().map(id -> student(id, "n", 20)).toList();
            }
        };
    }

    @Test
    void checkWritePermission_inaccessibleId_throws() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var probe = writeProbe(List.of("ok1"));
        var ex = assertThrows(OperationDisallowedException.class,
                () -> ModddelDataLineRule.checkWritePermission(probe, List.of("ok1", "bad1")));
        assertTrue(ex.getMessage().contains("bad1"));
    }

    @Test
    void checkWritePermission_allAccessible_passes() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var probe = writeProbe(List.of("ok1", "ok2"));
        assertDoesNotThrow(() -> ModddelDataLineRule.checkWritePermission(probe, List.of("ok1", "ok2")));
    }

    @Test
    void checkWritePermission_noRule_passes() {
        var probe = writeProbe(List.of());
        assertDoesNotThrow(() -> ModddelDataLineRule.checkWritePermission(probe, List.of("any")));
    }

    // ==================== applyPostFilter ====================

    @Test
    void applyPostFilter_partialMatch_throws() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var list = List.of(student("s1", "张三", 20), student("s2", "李四", 10));
        var ex = assertThrows(OperationDisallowedException.class,
                () -> ModddelDataLineRule.applyPostFilter(studentProbe(), list));
        assertTrue(ex.getMessage().contains("s2"));
    }

    @Test
    void applyPostFilter_allMatch_returnsList() {
        insertLineRule("student", "(age gt 18)", List.of("height"));
        var list = List.of(student("s1", "张三", 20), student("s2", "李四", 30));
        var result = ModddelDataLineRule.applyPostFilter(studentProbe(), list);
        assertEquals(2, result.size());
    }

    @Test
    void applyPostFilter_noRule_returnsList() {
        var list = List.of(student("s1", "张三", 10));
        assertEquals(1, ModddelDataLineRule.applyPostFilter(studentProbe(), list).size());
    }
}