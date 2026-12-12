package com.rofast.boot.repository;

import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.test.ModddelTestSupport;
import com.rofast.boot.tools.Tools;
import com.rofast.boot.zoneForTest.CrudProbe;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * DefaultDbRepository 流程控制特征测试：mock JdbcTemplate 捕获 SQL 文本与参数序列，
 * 锁定字段过滤、逻辑删除哨兵、EXTERNAL id 重写、_setNull、ListStr join、Time 截断、
 * 向量参数顺序、分页与树 DML 的现有行为（无数据库依赖）。
 */
@SuppressWarnings({"rawtypes", "unchecked"})
class DefaultDbRepositoryTest extends ModddelTestSupport {

    private static final String S = Tools.NOT_DEL_STR;

    private DefaultDbRepository repo;
    private JdbcTemplate template;
    private ModddelDefine define;

    @BeforeEach
    void setUp() throws Exception {
        clearEnvState();
        repo = new DefaultDbRepository();
        template = mock(JdbcTemplate.class);
        inject(repo, "lazyJdbcTemplate", template);
        inject(repo, "productName", "MariaDB");
        when(template.update(anyString(), any(Object[].class))).thenReturn(1);
        when(template.queryForList(anyString(), any(Object[].class))).thenReturn(new ArrayList<>());
        when(template.queryForList(anyString())).thenReturn(new ArrayList<>());
        when(template.queryForObject(anyString(), eq(Long.class), any(Object[].class))).thenReturn(7L);

        define = probeDefine();
        putModelDefine("crud-probe", define);
    }

    @AfterEach
    void tearDown() {
        clearEnvState();
    }

    // ==================== 基础设施 ====================

    @Test
    void exeDML_ddlRejected() {
        assertThrows(ConfigException.class, () -> repo.exeDML("CREATE TABLE x (id varchar(64))"));
        assertThrows(ConfigException.class, () -> repo.exeDML("  alter table x add c int"));
        assertThrows(ConfigException.class, () -> repo.exeDML("DROP TABLE x"));
        assertThrows(ConfigException.class, () -> repo.exeDML("truncate table x"));
        verify(template, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void exeDML_dmlPassesSqlAndParams() {
        assertEquals(1, repo.exeDML("update x set a = ? where id = ?", "v", "1"));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("update x set a = ? where id = ?", sql.getValue());
        assertArrayEquals(new Object[]{"v", "1"}, args.getValue());
    }

    @Test
    void query_passesThrough() {
        repo.query("select 1", "p");
        verify(template).queryForList("select 1", new Object[]{"p"});
    }

    @Test
    void restoreLogicallyDeleted_sqlAndParam() {
        repo.restoreLogicallyDeleted(define, "1");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("update `t_crud_probe` set `del_at` = '" + S + "' where `id` = ?", sql.getValue());
        assertArrayEquals(new Object[]{"1"}, args.getValue());
    }

    // ==================== insert ====================

    @Test
    void insert_basic_sqlAndParams() {
        assertEquals(1, repo.insert(define, List.of(probe("1", "张三", 30))));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age`)\nvalues (?, ?, ?);", sql.getValue());
        assertArrayEquals(new Object[]{"1", "张三", 30}, args.getValue());
    }

    @Test
    void insert_nullValue_literalNullNoParam() {
        repo.insert(define, List.of(probe("1", null, 30)));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age`)\nvalues (?, null, ?);", sql.getValue());
        assertArrayEquals(new Object[]{"1", 30}, args.getValue());
    }

    @Test
    void insert_multiRows_valuesInOrder() {
        repo.insert(define, List.of(probe("1", "a", 10), probe("2", "b", 20)));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age`)\nvalues (?, ?, ?), (?, ?, ?);", sql.getValue());
        assertArrayEquals(new Object[]{"1", "a", 10, "2", "b", 20}, args.getValue());
    }

    @Test
    void insert_listStrField_joinedByComma() throws Exception {
        addField(define, FieldType.ListStrField, "tags", 3, false);
        var p = probe("1", "张三", 30);
        p.setTags(List.of("a", "b"));
        repo.insert(define, List.of(p));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age` , `tags`)\nvalues (?, ?, ?, ?);", sql.getValue());
        assertArrayEquals(new Object[]{"1", "张三", 30, "a,b"}, args.getValue());
    }

    @Test
    void insert_timeField_truncatedToMillis() throws Exception {
        addField(define, FieldType.TimeField, "crtAt", 3, false);
        var p = probe("1", "张三", 30);
        p.setCrtAt(LocalDateTime.of(2026, 1, 1, 10, 0, 0, 123456789));
        repo.insert(define, List.of(p));
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(anyString(), args.capture());
        assertEquals(LocalDateTime.of(2026, 1, 1, 10, 0, 0, 123000000), args.getValue()[3]);
    }

    @Test
    void insert_auditAndRelationFields_skipped() throws Exception {
        addField(define, FieldType.StringField, "updBy", 3, false);
        addField(define, FieldType.TimeField, "delAt", 4, false);
        addField(define, FieldType.Many2One, "customer", 5, false);
        addField(define, FieldType.ListField, "items", 6, false);
        repo.insert(define, List.of(probe("1", "张三", 30)));
        var sql = ArgumentCaptor.forClass(String.class);
        verify(template).update(sql.capture(), any(Object[].class));
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age`)\nvalues (?, ?, ?);", sql.getValue());
    }

    @Test
    void insert_vectorField_mariaTemplate() throws Exception {
        addField(define, FieldType.VectorField, "embedding", 3, false);
        var p = probe("1", "张三", 30);
        p.setEmbedding("[0.1, 0.2]");
        repo.insert(define, List.of(p));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("insert into `t_crud_probe` ( `id` , `name` , `age` , `embedding`)\nvalues (?, ?, ?, VEC_FromText(?));", sql.getValue());
        assertArrayEquals(new Object[]{"1", "张三", 30, "[0.1, 0.2]"}, args.getValue());
    }

    @Test
    void insert_vectorField_mysqlRejected() throws Exception {
        addField(define, FieldType.VectorField, "embedding", 3, false);
        inject(repo, "productName", "MySQL");
        var p = probe("1", "张三", 30);
        p.setEmbedding("[0.1, 0.2]");
        assertThrows(ConfigException.class, () -> repo.insert(define, List.of(p)));
    }

    // ==================== update ====================

    @Test
    void update_basic_sqlAndParams() {
        var p = probe("1", "新名", null);
        assertEquals(1, repo.update(define, p));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" update `t_crud_probe` set `name` = ? where id = ?", sql.getValue());
        assertArrayEquals(new Object[]{"新名", "1"}, args.getValue());
    }

    @Test
    void update_logicDelete_appendsSentinel() {
        define.setLogicDelete(true);
        repo.update(define, probe("1", "新名", null));
        var sql = ArgumentCaptor.forClass(String.class);
        verify(template).update(sql.capture(), any(Object[].class));
        assertEquals(" update `t_crud_probe` set `name` = ? where id = ? and `del_at` = '" + S + "' ", sql.getValue());
    }

    @Test
    void update_noId_throws() {
        assertThrows(ParamDisallowedException.class, () -> repo.update(define, probe(null, "x", null)));
    }

    @Test
    void update_noEffectiveFields_returnsZeroWithoutSql() {
        assertEquals(0, repo.update(define, probe("1", null, null)));
        verify(template, never()).update(anyString(), any(Object[].class));
    }

    @Test
    void update_neverUpdateField_skipped() throws Exception {
        define.getFieldMap().get("name").setNeverUpdate(true);
        repo.update(define, probe("1", "新名", 40));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" update `t_crud_probe` set `age` = ? where id = ?", sql.getValue());
        assertArrayEquals(new Object[]{40, "1"}, args.getValue());
    }

    @Test
    void update_setNull_appendsNullAssignment() {
        var p = probe("1", "新名", null);
        p.set_setNull(List.of("age"));
        repo.update(define, p);
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" update `t_crud_probe` set `name` = ? , `age` = null where id = ?", sql.getValue());
        assertArrayEquals(new Object[]{"新名", "1"}, args.getValue());
    }

    @Test
    void update_setNull_notEmptyFieldSkipped_unknownFieldThrows() {
        define.getFieldMap().get("age").setNotEmpty(true);
        var p = probe("1", "新名", null);
        p.set_setNull(List.of("age"));
        repo.update(define, p);
        var sql = ArgumentCaptor.forClass(String.class);
        verify(template).update(sql.capture(), any(Object[].class));
        assertEquals(" update `t_crud_probe` set `name` = ? where id = ?", sql.getValue());

        var p2 = probe("2", "x", null);
        p2.set_setNull(List.of("ghost"));
        assertThrows(ParamDisallowedException.class, () -> repo.update(define, p2));
    }

    // ==================== delete ====================

    @Test
    void delete_physical_sqlAndParams() {
        assertEquals(1, repo.delete(define, List.of("1", "2"), null, null));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" delete from `t_crud_probe` where id in ( ?, ?)", sql.getValue());
        assertArrayEquals(new Object[]{"1", "2"}, args.getValue());
    }

    @Test
    void delete_logical_withAudit() {
        define.setLogicDelete(true);
        repo.delete(define, List.of("1", "2"), "u1", "张三");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" update `t_crud_probe` set upd_at = NOW(), upd_id = ?, upd_by = ?, `del_at` = NOW(3) where id in ( ?, ?)", sql.getValue());
        assertArrayEquals(new Object[]{"u1", "张三", "1", "2"}, args.getValue());
    }

    @Test
    void delete_logical_externalIdRewritten() {
        define.setLogicDelete(true);
        define.setIdFrom("EXTERNAL");
        repo.delete(define, List.of("1", "2"), null, null);
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals(" update `t_crud_probe` set upd_at = NOW(), `del_at` = NOW(3), `id` = CASE `id` WHEN ? THEN ? WHEN ? THEN ? END where id in ( ?, ?)", sql.getValue());
        Object[] params = args.getValue();
        assertEquals(6, params.length);
        assertEquals("1", params[0]);
        assertTrue(((String) params[1]).startsWith("1_"));
        assertTrue(((String) params[1]).length() <= 64);
        assertEquals("2", params[2]);
        assertTrue(((String) params[3]).startsWith("2_"));
        assertEquals("1", params[4]);
        assertEquals("2", params[5]);
    }

    @Test
    void delete_emptyIds_returnsZero_blankIdThrows() {
        assertEquals(0, repo.delete(define, List.of(), null, null));
        assertThrows(ParamDisallowedException.class, () -> repo.delete(define, List.of("1", ""), null, null));
        verify(template, never()).update(anyString(), any(Object[].class));
    }

    // ==================== select / count ====================

    @Test
    void select_basic_sqlSentinelSortAndPage() {
        define.setLogicDelete(true);
        repo.select(define, new PolishNotation("(name eq '张三')"), PolishConfig.of(0, 10));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForList(sql.capture(), args.capture());
        assertEquals("\nselect t.`id`,t.`name`\nfrom `t_crud_probe` t  \nwhere name = ? AND t.`del_at` = '" + S + "'  \norder by id desc \nlimit 0, 10", sql.getValue());
        assertArrayEquals(new Object[]{"张三"}, args.getValue());
    }

    @Test
    void select_delAtInPolish_sentinelNotDuplicated() {
        define.setLogicDelete(true);
        repo.select(define, new PolishNotation("(delAt eq '" + S + "')"), PolishConfig.of(0, 10));
        var sql = ArgumentCaptor.forClass(String.class);
        verify(template).queryForList(sql.capture(), any(Object[].class));
        assertFalse(sql.getValue().contains("AND t.`del_at`"));
    }

    @Test
    void select_many2OneField_resolvesToRefKeyColumn() throws Exception {
        var customerId = new ModddelField(FieldType.StringField, "customerId", "客户ID", false, 3, false, null);
        customerId.setGetter(CrudProbe.class.getMethod("getStatus")); // 探针无customerId字段，借用status getter不影响列名断言
        define.getFieldMap().put("customerId", customerId);
        var customer = new ModddelField(FieldType.Many2One, "customer", "客户", false, 4, false, null);
        customer.setRefKey("customerId");
        define.getFieldMap().put("customer", customer);

        repo.select(define, null, PolishConfig.of(0, 10).fields(List.of("customer")));
        var sql = ArgumentCaptor.forClass(String.class);
        verify(template).queryForList(sql.capture(), any(Object[].class));
        assertTrue(sql.getValue().startsWith("\nselect t.`id`,t.`customer_id`\n"), sql.getValue());
    }

    @Test
    void select_unknownField_throws() {
        assertThrows(ParamDisallowedException.class,
                () -> repo.select(define, null, PolishConfig.of(0, 10).fields(List.of("ghost"))));
    }

    @Test
    void select_similarQuery_vecParamsBeforeWhereParams() throws Exception {
        addField(define, FieldType.VectorField, "embedding", 3, false);
        var notation = new PolishNotation("(embedding similar 'hello')");
        notation.getSimilarQueries().get(0).setVectorString("[0.1, 0.2]");

        repo.select(define, notation, PolishConfig.of(0, 10));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForList(sql.capture(), args.capture());
        assertTrue(sql.getValue().contains("1.0 * VEC_DISTANCE(t.`embedding`, VEC_FromText(?)) AS `_similarity`"), sql.getValue());
        assertTrue(sql.getValue().contains("order by `_similarity` asc"), sql.getValue());
        assertArrayEquals(new Object[]{"[0.1, 0.2]"}, args.getValue());
    }

    @Test
    void count_sqlSentinelAndParams() {
        define.setLogicDelete(true);
        assertEquals(7L, repo.count(define, new PolishNotation("(name eq '张三')")));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForObject(sql.capture(), eq(Long.class), args.capture());
        assertEquals(" select count(1) as num\nfrom `t_crud_probe` t \nwhere name = ? AND t.`del_at` = '" + S + "' ", sql.getValue());
        assertArrayEquals(new Object[]{"张三"}, args.getValue());
    }

    // ==================== 结构与 ID ====================

    @Test
    void generateDDL_facadeDelegatesToDialect() {
        var ddl = repo.generateDDL(define);
        assertTrue(ddl.contains("CREATE TABLE"), ddl);
    }

    @Test
    void tableExists_sqlAndResult() {
        when(template.queryForList("show tables like 't_crud_probe';"))
                .thenReturn(List.of(Map.of("Tables_in_db (t_crud_probe)", "t_crud_probe")));
        assertTrue(repo.tableExists("t_crud_probe"));
        assertFalse(repo.tableExists("t_absent"));
    }

    @Test
    void loadMaxId_valueAndEmptyFallback() {
        when(template.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("maxId", 42L)));
        assertEquals("42", repo.loadMaxId(define));
        verify(template).queryForList("select max(CAST(id AS SIGNED)) as maxId from t_crud_probe where CAST(id AS SIGNED) > 0", new Object[]{});

        when(template.queryForList(anyString(), any(Object[].class))).thenReturn(List.of());
        assertEquals("0", repo.loadMaxId(define));
    }

    // ==================== 树模型维护 ====================

    @Test
    void updateTreeParent_rootAndChild() {
        repo.updateTreeParent("t_crud_probe", null, "1", "1");
        repo.updateTreeParent("t_crud_probe", "0", "0,1", "1");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template, times(2)).update(sql.capture(), args.capture());
        assertEquals("update `t_crud_probe` set parent_id = null, path = ? where id = ?", sql.getAllValues().get(0));
        assertArrayEquals(new Object[]{"1", "1"}, args.getAllValues().get(0));
        assertEquals("update `t_crud_probe` set parent_id = ?, path = ? where id = ?", sql.getAllValues().get(1));
        assertArrayEquals(new Object[]{"0", "0,1", "1"}, args.getAllValues().get(1));
    }

    @Test
    void cascadeTreePath_replaceWithLikePrefix() {
        repo.cascadeTreePath("t_crud_probe", "0,1", "0,2");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).update(sql.capture(), args.capture());
        assertEquals("update `t_crud_probe` set path = replace(path, ?, ?) where path like ?", sql.getValue());
        assertArrayEquals(new Object[]{"0,1", "0,2", "0,1,%"}, args.getValue());
    }

    @Test
    void selectTreeDescendantIds_findInSetWithSentinel() {
        when(template.queryForList(anyString(), any(Object[].class)))
                .thenReturn(List.of(Map.of("id", "1"), Map.of("id", "2")));
        assertEquals(List.of("1", "2"), repo.selectTreeDescendantIds(define, "1"));
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForList(sql.capture(), args.capture());
        assertEquals("select id from `t_crud_probe` where FIND_IN_SET(?, `path`) > 0 and `del_at` = '" + S + "'", sql.getValue());
        assertArrayEquals(new Object[]{"1"}, args.getValue());
    }

    @Test
    void selectTreeNodesByPath_idInPathCsv() {
        repo.selectTreeNodesByPath(define, "`id`, `name`", "1,2");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForList(sql.capture(), args.capture());
        assertEquals("select `id`, `name` from `t_crud_probe` where FIND_IN_SET(`id`, ?) > 0 and `del_at` = '" + S + "'", sql.getValue());
        assertArrayEquals(new Object[]{"1,2"}, args.getValue());
    }

    @Test
    void selectTreeDescendants_pathContainsId() {
        repo.selectTreeDescendants(define, "`id`", "1");
        var sql = ArgumentCaptor.forClass(String.class);
        var args = ArgumentCaptor.forClass(Object[].class);
        verify(template).queryForList(sql.capture(), args.capture());
        assertEquals("select `id` from `t_crud_probe` where FIND_IN_SET(?, `path`) > 0 and `del_at` = '" + S + "'", sql.getValue());
        assertArrayEquals(new Object[]{"1"}, args.getValue());
    }

    // ==================== 夹具 ====================

    private CrudProbe probe(String id, String name, Integer age) {
        var p = new CrudProbe();
        p.setId(id);
        p.setName(name);
        p.setAge(age);
        return p;
    }

    private ModddelDefine probeDefine() throws Exception {
        var d = new ModddelDefine();
        d.setModelCode("crud-probe");
        d.setTable("t_crud_probe");
        d.setSort("id desc");
        d.setDefaultFields(new ArrayList<>(List.of("id", "name")));
        addField(d, FieldType.StringField, "id", 0, true);
        addField(d, FieldType.StringField, "name", 1, false);
        addField(d, FieldType.IntegerField, "age", 2, false);
        return d;
    }

    private void addField(ModddelDefine d, FieldType type, String key, int index, boolean neverUpdate) throws Exception {
        var f = new ModddelField(type, key, key, false, index, neverUpdate, null);
        if (type == FieldType.StringField) {
            f.setLength(64);
        }
        String getter = "get" + Character.toUpperCase(key.charAt(0)) + key.substring(1);
        try {
            f.setGetter(CrudProbe.class.getMethod(getter));
        } catch (NoSuchMethodException ignored) {
            // 关系/List 等字段在 insert/select 中被跳过，不会触发 callGetter，无需探针 getter
        }
        d.getFieldMap().put(key, f);
    }

    private static void inject(Object target, String fieldName, Object value) throws Exception {
        var f = target.getClass().getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(target, value);
    }
}