package com.rofast.boot.repository;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Map;

/**
 * 数据库仓储接口：模型驱动 CRUD、DDL 生成、结构自检、树模型维护等通用数据库能力的统一入口。
 * <br/>
 * 本接口只保留方言无关的流程能力；SQL 文本差异（引号、转义、分页、DDL 等）收敛在 {@link ISqlDialect}，
 * 框架默认提供 {@link DefaultDbRepository} + {@link MariaDialect}（向量能力需 MariaDB 11.7+）。
 * <br/>
 * <b>扩展方式</b>：适配其他数据库时，编写 @ValueObject 模型实现 {@link ISqlDialect} 并注册到 modddel 环境
 * （Bootstrap 检测到用户实现后不再注册默认方言）；仅当流程控制也需定制时才替换 DbRepository Bean。
 */
public interface DbRepository {

    JdbcTemplate getJdbcTemplate();

    /**
     * 通用查询：执行调用方给定的 SQL（方言由调用方自行负责）。
     */
    List<Map<String, Object>> query(String sql, Object... params);

    /**
     * 通用 DML：执行调用方给定的 SQL，禁止 DDL（DDL 仅在初始化表结构时开放）。
     */
    int exeDML(String sql, Object... params);

    /**
     * 恢复逻辑删除的记录（del_at 重置为存活哨兵值）。
     */
    int restoreLogicallyDeleted(IReadOnlyDefine define, String id);

    int insert(IReadOnlyDefine define, List<? extends Modddel> models);

    int update(IReadOnlyDefine define, Modddel model);

    int delete(IReadOnlyDefine define, List<String> ids, String updId, String updBy);

    List<? extends Modddel> select(IReadOnlyDefine define, PolishNotation polish, PolishConfig config);

    Long count(IReadOnlyDefine define, PolishNotation polish);

    /**
     * 按模型定义生成建表 DDL（含索引、注释、逻辑删除哨兵列）。门面方法，委托当前 SQL 方言。
     */
    String generateDDL(IReadOnlyDefine define);

    /**
     * 判断模型对应的表是否已存在。
     */
    boolean tableExists(String table);

    /**
     * 对比数据库实际表结构与模型定义，返回差异描述行（含修复建议 SQL）。
     * 空列表表示结构一致。门面方法，委托当前 SQL 方言。
     */
    List<String> checkStructure(IReadOnlyDefine define);

    /**
     * 查询当前模型最大的数值型 ID（用于 DB 号段 ID 生成器），无数据时返回 "0"。
     */
    String loadMaxId(IReadOnlyDefine define);

    // ==================== 树模型维护（TreeDbModddel 专用） ====================

    /**
     * 更新树节点的父节点与路径。parentId 为空表示移动到根节点（parent_id 置 null）。
     */
    int updateTreeParent(String table, String parentId, String path, String id);

    /**
     * 级联替换所有子节点 path 的前缀（节点移动后调用）。
     */
    int cascadeTreePath(String table, String oldPathPrefix, String newPathPrefix);

    /**
     * 查询 path 中包含指定 ID 的所有存活节点 ID（含自身，用于树形级联删除）。
     */
    List<String> selectTreeDescendantIds(IReadOnlyDefine define, String id);

    /**
     * 查询 path 链上的所有祖先节点（按逗号分隔的 path 字符串匹配 id）。
     *
     * @param fieldsSql 已转换好的查询字段 SQL 片段（snake_case，已 quote）
     * @param pathCsv   当前节点的 path 逗号串
     */
    List<Map<String, Object>> selectTreeNodesByPath(IReadOnlyDefine define, String fieldsSql, String pathCsv);

    /**
     * 查询 path 中包含指定 ID 的所有存活节点（含自身，用于树形子节点加载）。
     *
     * @param fieldsSql 已转换好的查询字段 SQL 片段（snake_case，已 quote）
     */
    List<Map<String, Object>> selectTreeDescendants(IReadOnlyDefine define, String fieldsSql, String id);

    /**
     * 关系字段空值判断用的子查询：查出关联模型中引用键非空的所有值。
     */
    default String relationNullSubQuery(String relatedModelCode, String refKey) {
        return RelationSqlCompiler.relationNullInSubQuery(relatedModelCode, refKey);
    }
}