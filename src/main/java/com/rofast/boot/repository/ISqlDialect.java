package com.rofast.boot.repository;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;

import java.util.List;

/**
 * SQL 方言接口：收敛所有因数据库而异的 SQL 文本与能力差异
 * （标识符引号、值转义、分页、时间函数、集合包含、DDL 生成、结构自检、向量能力等）。
 * <br/>
 * 框架默认提供 {@link MariaDialect}（MySQL/MariaDB 方言，向量能力需 MariaDB 11.7+），
 * 由 ModddelBootstrap 在基础设施层条件注册（用户未注册自己的实现时）。
 * <br/>
 * <b>扩展方式</b>：适配其他数据库时，编写 @ValueObject 模型类实现本接口并注册到 modddel 环境：
 * <pre>
 *     {@code
 *     @ValueObject(code = "my-pg-dialect", name = "PostgreSQL方言")
 *     public class PgDialect extends ValueObjectModddel<PgDialect> implements ISqlDialect { ... }
 *     }
 * </pre>
 * <b>无状态契约</b>：方言实例经静态注册表解析、可能被缓存复用，实现类不得持有连接级状态。
 * 数据库产品标记由 {@link DbRepository} 在首次连接时探测并作为 productName 参数传入；
 * productName 为 null 表示尚未探测（如静态 DDL 生成场景），实现应按乐观路径处理。
 */
@ModddelInterface
public interface ISqlDialect {

    /**
     * 标识符加引号（MySQL/MariaDB 为反引号，标准 SQL 为双引号）。
     */
    String quote(String identifier);

    /**
     * SQL 字面量值转义（方言感知）：返回可直接嵌入单引号字符串的文本，null 返回空串。
     * <br/>
     * 反斜杠是否为转义符因数据库而异（MySQL/MariaDB 是，PG 默认不是），
     * 拼接 SQL 文本时必须经由本钩子，不要自行转义。
     * 注意：null 的 SQL NULL 语义由调用方自行处理，本方法只负责非空值的文本转义。
     */
    String escapeValue(Object value);

    /**
     * 集合包含判断表达式（布尔语义），如 MySQL 的 FIND_IN_SET(needle, column) > 0。
     * 树模型 path 查询与 polish 引擎 has/not_has 共用。
     *
     * @param needleSql 待查值的 SQL 文本（已转义的字面量或 ? 占位符）
     * @param columnSql 逗号分隔列的 SQL 引用（已 quote）
     */
    String findInSetExpr(String needleSql, String columnSql);

    /**
     * 分页子句（不含前导空白），如 MySQL 的 "limit from, size"。
     */
    String pageClause(int from, int size);

    /**
     * 当前时间表达式，precision 为毫秒精度（0 表示秒级，如 NOW()；3 表示 NOW(3)）。
     */
    String nowExpr(int precision);

    /**
     * 查询最大数值 ID 的 SQL（结果列别名必须为 maxId）。
     */
    String maxIdSql(String table);

    /**
     * 判断表存在性的查询 SQL（有结果行即存在）。
     */
    String tableExistsSql(String table);

    /**
     * 按模型定义生成建表 DDL（含索引、注释、逻辑删除哨兵列）。
     *
     * @param productName 数据库产品名（首次连接探测），null 表示尚未探测
     */
    String generateDDL(IReadOnlyDefine define, String productName);

    /**
     * 对比数据库实际表结构与模型定义，返回差异描述行（含修复建议 SQL）。
     * 空列表表示结构一致。JdbcTemplate 由实现自行从容器获取。
     */
    List<String> checkStructure(IReadOnlyDefine define);

    /**
     * 是否支持向量字段（VectorField）。productName 为 null（尚未探测）时按乐观路径返回 true。
     */
    boolean supportsVector(String productName);

    /**
     * 向量值插入占位模板（含 ? 占位符），如 VEC_FromText(?)。
     * 调用方（DbRepository）已先经 supportsVector 校验能力。
     */
    String vectorInsertTemplate();

    /**
     * 向量值更新赋值模板（含 ? 占位符）。
     */
    String vectorAssignTemplate();

    /**
     * 向量列查询表达式（转文本），columnRef 为已加引号的列引用（如 t.`emb`）。
     */
    String vectorSelectExpr(String columnRef);

    /**
     * 向量距离表达式（含一个 ? 占位符接收查询向量文本）。
     */
    String vectorDistanceExpr(String columnRef);

    /**
     * 数据库产品校验：仓储首次获取连接时调用一次，不匹配时抛 ConfigException fail-fast。
     */
    void validateProduct(String productName);
}