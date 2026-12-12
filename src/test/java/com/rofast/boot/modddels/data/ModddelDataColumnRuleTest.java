package com.rofast.boot.modddels.data;

import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.zoneForTest.Student;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 列级数据规则特征测试：规则解析与占位符、查询黑名单裁剪、
 * 编辑白名单（多规则并集、无匹配全开放）、盲写防护、gainEditAllow 接口。
 */
class ModddelDataColumnRuleTest extends DataRuleTestSupport {

    // ==================== getColumnRules ====================

    @Test
    void getColumnRules_disabled_returnsEmpty() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        setDataRuleEnabled(false);
        assertEquals(List.of(), columnRule().getColumnRules("student"));
    }

    @Test
    void getColumnRules_noRole_returnsEmpty() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_ROLE_ID);
        assertEquals(List.of(), columnRule().getColumnRules("student"));
    }

    @Test
    void getColumnRules_skipFlag_returnsEmpty() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        assertEquals(List.of(), columnRule().getColumnRules("student"));
    }

    @Test
    void getColumnRules_otherModel_returnsEmpty() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        assertEquals(List.of(), columnRule().getColumnRules("teacher"));
    }

    @Test
    void getColumnRules_parsedWithPlaceholder() {
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_USER_ID, "u100");
        insertColumnRule("student", "c1", "(crtId eq '${userId}')", List.of("height"), List.of("name"));
        var rules = columnRule().getColumnRules("student");
        assertEquals(1, rules.size());
        assertEquals("u100", rules.get(0).notation().getField("crtId", JudgeSymbol.EQ));
        assertEquals(List.of("height"), rules.get(0).queryForbidden());
        assertEquals(List.of("name"), rules.get(0).editAllowed());
    }

    // ==================== 查询结果裁剪（黑名单） ====================

    @Test
    void stripResults_matchingRule_nullsForbidden() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), null);
        var matched = student("s1", "张三", 20);
        matched.setHeight(1.75);
        var unmatched = student("s2", "李四", 10);
        unmatched.setHeight(1.60);
        columnRule().stripColumnFieldsFromResults("student", List.of(matched, unmatched));
        assertNull(matched.getHeight());
        assertEquals(1.60, unmatched.getHeight());
        assertEquals("张三", matched.getName());
    }

    @Test
    void stripResults_noRules_untouched() {
        var s = student("s1", "张三", 20);
        s.setHeight(1.75);
        columnRule().stripColumnFieldsFromResults("student", List.of(s));
        assertEquals(1.75, s.getHeight());
    }

    // ==================== 更新参数裁剪（白名单） ====================

    @Test
    void stripParams_whitelist_clearsOtherFields() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        var param = student("s1", "张三", 20);
        param.setHeight(1.75);
        param.set_setNull(new ArrayList<>(List.of("age", "name")));
        columnRule().stripColumnFieldsFromParams("student", List.of(param));
        assertNull(param.getAge());
        assertNull(param.getHeight());
        assertEquals("张三", param.getName());
        assertEquals("s1", param.getId());
        // _setNull 只保留允许编辑的字段
        assertEquals(List.of("name"), param.get_setNull());
    }

    @Test
    void stripParams_noRuleMatch_untouched() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        var param = student("s1", "张三", 10);
        param.setHeight(1.75);
        columnRule().stripColumnFieldsFromParams("student", List.of(param));
        assertEquals(10, param.getAge());
        assertEquals(1.75, param.getHeight());
    }

    @Test
    void stripParams_multipleRules_allowUnion() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        insertColumnRule("student", "c2", "(age gt 18)", List.of("height"), List.of("age"));
        var param = student("s1", "张三", 20);
        param.setHeight(1.75);
        columnRule().stripColumnFieldsFromParams("student", List.of(param));
        assertEquals("张三", param.getName());
        assertEquals(20, param.getAge());
        assertNull(param.getHeight());
    }

    // ==================== gainAllowFields ====================

    @Test
    void gainAllowFields_emptyEditAllowed_usesDefaultFields() {
        var rule = new ModddelDataColumnRule.ColumnRuleParsed(null, List.of("height"), null);
        var allow = columnRule().gainAllowFields("student", rule);
        assertTrue(allow.contains("name"));
        assertTrue(allow.contains("age"));
        assertFalse(allow.contains("height"));
    }

    @Test
    void gainAllowFields_excludesQueryForbidden_preventsBlindWrite() {
        var rule = new ModddelDataColumnRule.ColumnRuleParsed(null, List.of("height"), List.of("name", "height"));
        assertEquals(List.of("name"), columnRule().gainAllowFields("student", rule));
    }

    @Test
    void gainAllowFields_unknownModel_returnsEmpty() {
        var rule = new ModddelDataColumnRule.ColumnRuleParsed(null, null, List.of("name"));
        assertEquals(List.of(), columnRule().gainAllowFields("no-such-model", rule));
    }

    // ==================== gainEditAllow ====================

    /** 覆写 clazzMap 用的探针：selectById 返回罐头数据，绕开 DB 仓储。 */
    public static class StudentProbe extends Student {
        static Student canned;

        @Override
        public String gainModelCode() {
            return "student";
        }

        @Override
        public Student selectById(String id, String fields) {
            return canned;
        }
    }

    @Test
    void gainEditAllow_noRules_allDirectFieldsMinusAudit() {
        StudentProbe.canned = student("s1", "张三", 20);
        overrideClazz("student", StudentProbe.class);
        var result = columnRule().gainEditAllow(java.util.Map.of("modelCode", "student", "id", "s1"));
        var allow = result.getData().getEditAllowed();
        assertTrue(allow.contains("name"));
        assertTrue(allow.contains("age"));
        assertFalse(allow.contains("id"));
        assertFalse(allow.contains("crtAt"));
        assertFalse(allow.contains("delAt"));
        // finally 中已清理跳过标志
        assertNull(ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE));
    }

    @Test
    void gainEditAllow_matchingRule_whitelistOnly() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        StudentProbe.canned = student("s1", "张三", 20);
        overrideClazz("student", StudentProbe.class);
        var result = columnRule().gainEditAllow(java.util.Map.of("modelCode", "student", "id", "s1"));
        assertEquals(List.of("name"), result.getData().getEditAllowed());
    }

    @Test
    void gainEditAllow_noRuleMatch_emptyAllow() {
        insertColumnRule("student", "c1", "(age gt 18)", List.of("height"), List.of("name"));
        StudentProbe.canned = student("s1", "张三", 10);
        overrideClazz("student", StudentProbe.class);
        var result = columnRule().gainEditAllow(java.util.Map.of("modelCode", "student", "id", "s1"));
        assertEquals(List.of(), result.getData().getEditAllowed());
    }

    @Test
    void gainEditAllow_recordNotFound_nullData() {
        StudentProbe.canned = null;
        overrideClazz("student", StudentProbe.class);
        var result = columnRule().gainEditAllow(java.util.Map.of("modelCode", "student", "id", "s1"));
        assertNull(result.getData());
    }

    @Test
    void gainEditAllow_missingParams_nullData() {
        assertNull(columnRule().gainEditAllow(java.util.Map.of("modelCode", "student")).getData());
        assertNull(columnRule().gainEditAllow(java.util.Map.of("id", "s1")).getData());
    }
}