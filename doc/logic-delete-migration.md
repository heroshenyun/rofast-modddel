# 逻辑删除哨兵值迁移指南

## 一、语义变更说明

`delAt` 从「NULL = 存活」改为「哨兵值 = 存活」：

| | 旧语义 | 新语义 |
|---|---|---|
| 存活记录 | `del_at IS NULL` | `del_at = '1970-01-01 00:00:00.000'` |
| 已删记录 | `del_at = NOW()`（秒级） | `del_at = NOW(3)`（毫秒级） |
| 列定义 | `DATETIME(3) NULL` | `DATETIME(3) NOT NULL DEFAULT '1970-01-01 00:00:00.000'` |
| 唯一索引 | `(业务字段, del_at)` 对存活行失效（NULL 被豁免） | `(业务字段, del_at)` 对存活行由数据库硬保证 |

常量单一来源：`Tools.NOT_DEL_TIME`（LocalDateTime）/ `Tools.NOT_DEL_STR`（SQL 字面量）。

**变更动机**：MySQL/MariaDB 唯一索引对含 NULL 的键值不做去重，旧方案下存活行的业务唯一约束实际无人保证；
哨兵值让存活行键值确定可比，唯一约束真正生效。同时 `NOW(3)` 修复了同秒「删-建-再删」撞唯一键的精度问题。

## 二、升级步骤（需要维护窗口）

> **顺序不可颠倒**：旧代码用 `del_at IS NULL` 过滤，数据回填后旧代码会查空；
> 新代码用哨兵过滤，未回填的旧数据（NULL）对新代码不可见。因此必须：**停应用 → 迁移数据 → 部署新版本**。

对每张开启逻辑删除的表（`del_at` 列存在的表），依次执行：

### 1. 查重（必须先清理，否则第 3 步后唯一索引立即冲突）

对每个声明了 `unique=true` 的业务字段检查重复存活行：

```sql
SELECT `code`, COUNT(*) AS n
FROM `t_xxx`
WHERE `del_at` IS NULL
GROUP BY `code`
HAVING n > 1;
```

有结果则先人工清理（保留一条，其余物理删除或改值），再进入下一步。

### 2. 回填存活行

```sql
UPDATE `t_xxx`
SET `del_at` = '1970-01-01 00:00:00.000'
WHERE `del_at` IS NULL;
```

### 3. 收紧列定义

```sql
ALTER TABLE `t_xxx`
MODIFY COLUMN `del_at` DATETIME(3) NOT NULL DEFAULT '1970-01-01 00:00:00.000' COMMENT '删除时间';
```

唯一索引 `uk_xxx (业务字段, del_at)` 已包含 del_at，**无需重建**，回填后自动对存活行生效。

### 4. 部署新版本脚手架与应用

新表由 `DDLTools.generate()` 直接按新定义创建，无需迁移。
`DbStructure` 结构比对已对 delAt 特判，不会误报 nullable 不一致。

## 三、表达式迁移（应用侧必查）

新框架对 `(delAt is null)` / `(delAt is_not null)` **解析期直接抛异常**（fail-fast），
因为哨兵语义下前者恒假、后者恒真，静默放行会造成权限泄露。替换规则：

| 旧写法 | 新写法 |
|---|---|
| `(delAt is null)` | `(delAt eq '1970-01-01 00:00:00.000')` |
| `(delAt is_not null)` | `(delAt not_eq '1970-01-01 00:00:00.000')` |
| `or (delAt is null)(delAt is_not null)` | `or (delAt eq '1970-01-01 00:00:00.000')(delAt not_eq '1970-01-01 00:00:00.000')` |

需要排查的位置（框架不存储表达式，以下均在应用侧）：

1. **行权限规则来源**：`DataLineRuleLoader` 实现返回的 `expr`（应用自己的库表/配置）；
2. **持久化的用户查询**：应用存储的波兰表达式（收藏的筛选条件、报表条件等）；
3. **文档与示例模板**：项目内教写 `delAt is null` 的提示词、README、代码模板等文本；
4. **裸 SQL**：`query()` / `exeDML()` 直通数据库，`del_at IS NULL` 会**静默查空**，
   必须改为 `del_at = '1970-01-01 00:00:00.000'`。此项无 fail-fast 保护，只能人工排查。

## 四、其他行为说明

- **EXTERNAL 策略 id 重写保留**：逻辑删除时已删行 id 仍重写为 `原id_时间戳` 以腾出主键；
  历史已重写数据不做还原。restore 只恢复 `del_at` 为哨兵值，不还原被重写的 id（已知限制，与旧版一致）。
- **排序行为不变**：MySQL 中 NULL 升序排最前，哨兵值 1970 同样排最前。
- **时间范围查询不变**：`delAt gt '2020-01-01'` 等范围条件天然排除哨兵值，与旧版排除 NULL 的行为一致。
- **内存模型不受影响**：仅 DbModddel 系列有 delAt；波兰表达式内存求值路径无变化。