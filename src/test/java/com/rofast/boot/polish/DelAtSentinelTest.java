package com.rofast.boot.polish;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.polish.support.JudgeSymbol;
import com.rofast.boot.polish.support.ValueType;
import com.rofast.boot.repository.MariaDialect;
import com.rofast.boot.repository.PolishSqlCompiler;
import com.rofast.boot.tools.Tools;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 逻辑删除哨兵值语义单测（无数据库依赖）：
 * 1. (delAt is null)/(delAt is_not null) 解析期与程序化构造均 fail-fast；
 * 2. 哨兵 eq/not_eq 表达式的 SQL 生成与内存求值；
 * 3. 其他字段的 is null 语义不受影响；
 * 4. DDL 中 del_at 列 NOT NULL DEFAULT 哨兵，联合唯一索引含 del_at。
 */
class DelAtSentinelTest {

    // ===================== fail-fast 拒绝 =====================

    @Test
    void parse_delAtIsNull_rejected() {
        assertThrows(ParamDisallowedException.class,
                () -> new PolishNotation("(delAt is null)"));
    }

    @Test
    void parse_delAtIsNotNull_rejected() {
        assertThrows(ParamDisallowedException.class,
                () -> new PolishNotation("(delAt is_not null)"));
    }

    @Test
    void parse_nestedDelAtIsNull_rejected() {
        assertThrows(ParamDisallowedException.class,
                () -> new PolishNotation("and (owner eq 'u1')(delAt is null)"));
    }

    @Test
    void programmatic_delAtIsNull_rejected() {
        assertThrows(ParamDisallowedException.class,
                () -> new PolishExpression("delAt", JudgeSymbol.IS, null, ValueType.NULL));
        assertThrows(ParamDisallowedException.class,
                () -> new PolishExpression("delAt", JudgeSymbol.IS_NOT, null, ValueType.NULL));
    }

    // ===================== 哨兵表达式 =====================

    @Test
    void sentinelEq_whereSql() {
        var notation = new PolishNotation("(delAt eq '" + Tools.NOT_DEL_STR + "')");
        assertEquals("del_at = '" + Tools.NOT_DEL_STR + "'",
                PolishSqlCompiler.compileText(notation).trim());
    }

    @Test
    void sentinelEq_parameterizedSql() {
        var notation = new PolishNotation("(delAt eq '" + Tools.NOT_DEL_STR + "')");
        var result = PolishSqlCompiler.compile(notation);
        assertEquals("del_at = ?", result.getSql().trim());
        assertEquals(1, result.getParams().size());
        assertEquals(Tools.NOT_DEL_STR, result.getParams().get(0));
    }

    @Test
    void sentinelEq_inMemoryTest() {
        var alive = new PolishNotation("(delAt eq '" + Tools.NOT_DEL_STR + "')");
        assertTrue(alive.test(Map.of("delAt", Tools.NOT_DEL_STR)));
        assertFalse(alive.test(Map.of("delAt", "2026-12-09 10:00:00.000")));

        var deleted = new PolishNotation("(delAt not_eq '" + Tools.NOT_DEL_STR + "')");
        assertFalse(deleted.test(Map.of("delAt", Tools.NOT_DEL_STR)));
        assertTrue(deleted.test(Map.of("delAt", "2026-12-09 10:00:00.000")));
    }

    @Test
    void initHelperTautology_parses() {
        // ModddelInitHelper 的恒真式：存活 or 已删除，覆盖全部记录
        var notation = new PolishNotation(
                "or (delAt eq '" + Tools.NOT_DEL_STR + "')(delAt not_eq '" + Tools.NOT_DEL_STR + "')");
        assertTrue(notation.test(Map.of("delAt", Tools.NOT_DEL_STR)));
        assertTrue(notation.test(Map.of("delAt", "2026-12-09 10:00:00.000")));
    }

    @Test
    void otherField_isNull_unaffected() {
        var notation = new PolishNotation("(owner is null)");
        assertTrue(PolishSqlCompiler.compileText(notation).contains("is null"));
        assertTrue(notation.test(Map.of("other", "x")));
    }

    // ===================== DDL 生成 =====================

    @Test
    void ddl_delAt_notNullDefaultSentinel() {
        var ddl = normalize(new MariaDialect().generateDDL(buildDefine(), null));
        assertTrue(ddl.contains("`del_at` DATETIME(3) NOT NULL DEFAULT '" + Tools.NOT_DEL_STR + "'"),
                "del_at 列应为 NOT NULL DEFAULT 哨兵值，实际DDL:\n" + ddl);
        assertFalse(ddl.contains("`del_at` DATETIME(3) NULL"),
                "del_at 列不应再是 NULL 定义");
    }

    @Test
    void ddl_uniqueKey_containsDelAt() {
        var ddl = normalize(new MariaDialect().generateDDL(buildDefine(), null));
        assertTrue(ddl.contains("UNIQUE KEY `uk_code` (`code`, `del_at`)"),
                "联合唯一索引应包含 del_at，实际DDL:\n" + ddl);
    }

    private static String normalize(String sql) {
        return sql.replaceAll("\\s+", " ");
    }

    private ModddelDefine buildDefine() {
        var define = new ModddelDefine();
        define.setTable("t_sentinel_test");
        define.setModelName("哨兵测试");
        define.setLogicDelete(true);

        var code = new ModddelField(FieldType.StringField, "code", "编码", true, 1, false, null);
        code.setLength(64);
        code.setUnique(true);
        define.getFieldMap().put("code", code);

        // delAt 保持 notEmpty=false（insert 校验先于赋值），DDL 侧特判 NOT NULL
        var delAt = new ModddelField(FieldType.TimeField, "delAt", "删除时间", false, 2, true, null);
        define.getFieldMap().put("delAt", delAt);
        return define;
    }
}