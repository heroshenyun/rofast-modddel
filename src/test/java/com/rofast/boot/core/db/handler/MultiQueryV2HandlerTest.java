package com.rofast.boot.core.db.handler;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.polish.PolishExpression;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.node.ExprPolishNode;
import com.rofast.boot.repository.PolishSqlCompiler;
import com.rofast.boot.test.ModddelTestSupport;
import com.rofast.boot.zoneForTest.Student;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MultiQueryV2Handler 关系级联 SQL 编译特征测试（无数据库依赖）：
 * 在 SQL 模板收编进 repository 层编译器之前，逐字锁定 EXISTS/IN 子查询、
 * 数据规则合并、relationNull 改写的现有输出（SQL 文本 + 参数序列）。
 * <br/>
 * 宿主以匿名 Student 子类桩替代：env(modelCode) 返回按模型编码预置数据规则的桩模型，
 * 模型定义经 putModelDefine 直接注入静态 modelMap，绕开 Spring 与类扫描。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class MultiQueryV2HandlerTest extends ModddelTestSupport {

    @BeforeEach
    void setUp() {
        clearEnvState();
        putModelDefine("test-order", orderDefine());
        putModelDefine("test-customer", customerDefine());
        putModelDefine("test-city", cityDefine());
    }

    @AfterEach
    void tearDown() {
        clearEnvState();
    }

    // ===================== EXISTS / IN 子查询 =====================

    @Test
    void many2One_eq_buildsInSubQuery() {
        var notation = apply("(customer.name eq '张三')", "test-order", Map.of());
        var expr = soleExpr(notation);
        String expected = "t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE t1.`name` = ?\n"
                + ")";
        assertEquals(expected, expr.getRawSql());
        assertArrayEquals(new Object[]{"张三"}, expr.getRawParams());

        // rawSql/rawParams 经编译器透传，最终 where 与参数一致
        var result = PolishSqlCompiler.compile(notation);
        assertEquals(expected, result.getSql());
        assertEquals(List.of("张三"), result.getParams());
    }

    @Test
    void one2Many_gt_buildsExists() {
        var expr = soleExpr(apply("(orders.amount gt 100)", "test-customer", Map.of()));
        assertEquals("EXISTS (\n"
                + "    SELECT 1 FROM `test_order` t1\n"
                + "    WHERE t1.`customer_id` = t.`id`\n"
                + "        AND t1.`amount` > ?\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{100L}, expr.getRawParams());
    }

    @Test
    void twoLevel_many2One_buildsNestedIn() {
        var expr = soleExpr(apply("(customer.city.name eq '北京')", "test-order", Map.of()));
        assertEquals("t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE t1.`city_id` IN (\n"
                + "    SELECT t2.`id` FROM `test_city` t2\n"
                + "    WHERE t2.`name` = ?\n"
                + ")\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"北京"}, expr.getRawParams());
    }

    @Test
    void tailLike_wrapsPercent() {
        var expr = soleExpr(apply("(customer.name like '张')", "test-order", Map.of()));
        assertEquals("t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE t1.`name` like ?\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"%张%"}, expr.getRawParams());
    }

    @Test
    void tailInList_expandsPlaceholders() {
        var expr = soleExpr(apply("(customer.name in 'a','b')", "test-order", Map.of()));
        assertEquals("t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE t1.`name` in  ( ? , ? ) \n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"a", "b"}, expr.getRawParams());
    }

    // ===================== 数据规则合并 =====================

    @Test
    void dataRule_appendedAtTail_afterValueParams() {
        var rules = Map.of("test-customer", new PolishNotation("(status eq 'ACTIVE')"));
        var expr = soleExpr(apply("(customer.name eq '张三')", "test-order", rules));
        assertEquals("t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE t1.`name` = ? AND status = ?\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"张三", "ACTIVE"}, expr.getRawParams());
    }

    @Test
    void dataRule_existsBranch_ruleParamsFirst() {
        // 规则文本拼在内层条件之前，规则参数也相应插在内层参数之前（占位符与参数对齐）
        var rules = Map.of("test-customer", new PolishNotation("(status eq 'ACTIVE')"));
        var expr = soleExpr(apply("(orders.amount gt 100)", "test-customer", rules));
        assertEquals("EXISTS (\n"
                + "    SELECT 1 FROM `test_order` t1\n"
                + "    WHERE t1.`customer_id` = t.`id`\n"
                + "        AND status = ?\n"
                + "        AND t1.`amount` > ?\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"ACTIVE", 100L}, expr.getRawParams());
    }

    @Test
    void dataRule_inBranch_ruleParamsFirst() {
        // 同上：规则参数插在内层参数之前
        var rules = Map.of("test-order", new PolishNotation("(status eq 'NEW')"));
        var expr = soleExpr(apply("(customer.name eq '张三')", "test-order", rules));
        assertEquals("t.`customer_id` IN (\n"
                + "    SELECT t1.`id` FROM `test_customer` t1\n"
                + "    WHERE status = ?\n"
                + "        AND t1.`name` = ?\n"
                + ")", expr.getRawSql());
        assertArrayEquals(new Object[]{"NEW", "张三"}, expr.getRawParams());
    }

    // ===================== relationNull 改写 =====================

    @Test
    void relationNull_owning_isNull() {
        var expr = soleExpr(apply("(customer is null)", "test-order", Map.of()));
        assertEquals("t.`customer_id` IS NULL", expr.getRawSql());
        assertNull(expr.getRawParams());
    }

    @Test
    void relationNull_owning_isNotNull() {
        var expr = soleExpr(apply("(customer is_not null)", "test-order", Map.of()));
        assertEquals("t.`customer_id` IS NOT NULL", expr.getRawSql());
    }

    @Test
    void relationNull_nonOwning_isNull_refTable() {
        // 子查询探测关联模型表（外键所在表），与 V1 的 relationNullSubQuery 语义一致
        var expr = soleExpr(apply("(orders is null)", "test-customer", Map.of()));
        assertEquals("NOT EXISTS (\n"
                + "    SELECT 1 FROM `test_order` t_rn\n"
                + "    WHERE t_rn.`customer_id` = t.`id`\n"
                + ")", expr.getRawSql());
    }

    @Test
    void relationNull_nonOwning_isNotNull_refTable() {
        var expr = soleExpr(apply("(orders is_not null)", "test-customer", Map.of()));
        assertEquals("EXISTS (\n"
                + "    SELECT 1 FROM `test_order` t_rn\n"
                + "    WHERE t_rn.`customer_id` = t.`id`\n"
                + ")", expr.getRawSql());
    }

    // ===================== 拒绝路径 =====================

    @Test
    void many2Many_cascade_rejected() {
        assertThrows(ParamDisallowedException.class,
                () -> apply("(tags.name eq 'x')", "test-order", Map.of()));
    }

    // ===================== 夹具 =====================

    private PolishNotation apply(String sentence, String rootModelCode, Map<String, PolishNotation> rules) {
        var notation = new PolishNotation(sentence);
        var define = ModddelEnvironment.gainModel(rootModelCode);
        handler(rules).applyMultiQueryV2(notation, define, "t");
        return notation;
    }

    private static PolishExpression soleExpr(PolishNotation notation) {
        return ((ExprPolishNode) notation.getRootNode()).getExpression();
    }

    private MultiQueryV2Handler handler(Map<String, PolishNotation> rules) {
        Modddel<?> host = new Student() {
            @Override
            public Modddel env(String modelCode) {
                var rule = rules.get(modelCode);
                return new Student() {
                    @Override
                    public PolishNotation applyDataFilter(PolishNotation polishNotation) {
                        return rule;
                    }
                };
            }
        };
        return new MultiQueryV2Handler(host);
    }

    private ModddelDefine orderDefine() {
        var define = new ModddelDefine();
        define.setModelCode("test-order");
        define.setTable("test_order");
        var customer = new ModddelField(FieldType.Many2One, "customer", "客户", false, 1, false, null);
        customer.setRefKey("customerId");
        customer.setRefModel("test-customer");
        define.getFieldMap().put("customer", customer);
        var amount = new ModddelField(FieldType.IntegerField, "amount", "金额", false, 2, false, null);
        define.getFieldMap().put("amount", amount);
        var status = new ModddelField(FieldType.StringField, "status", "状态", false, 3, false, null);
        define.getFieldMap().put("status", status);
        var tags = new ModddelField(FieldType.Many2Many, "tags", "标签", false, 4, false, null);
        tags.setRefKey("tagId");
        tags.setRefModel("test-city");
        define.getFieldMap().put("tags", tags);
        return define;
    }

    private ModddelDefine customerDefine() {
        var define = new ModddelDefine();
        define.setModelCode("test-customer");
        define.setTable("test_customer");
        var name = new ModddelField(FieldType.StringField, "name", "名称", false, 1, false, null);
        define.getFieldMap().put("name", name);
        var status = new ModddelField(FieldType.StringField, "status", "状态", false, 2, false, null);
        define.getFieldMap().put("status", status);
        var city = new ModddelField(FieldType.Many2One, "city", "城市", false, 3, false, null);
        city.setRefKey("cityId");
        city.setRefModel("test-city");
        define.getFieldMap().put("city", city);
        var orders = new ModddelField(FieldType.One2Many, "orders", "订单", false, 4, false, null);
        orders.setRefKey("customerId");
        orders.setRefModel("test-order");
        define.getFieldMap().put("orders", orders);
        return define;
    }

    private ModddelDefine cityDefine() {
        var define = new ModddelDefine();
        define.setModelCode("test-city");
        define.setTable("test_city");
        var name = new ModddelField(FieldType.StringField, "name", "名称", false, 1, false, null);
        define.getFieldMap().put("name", name);
        return define;
    }
}