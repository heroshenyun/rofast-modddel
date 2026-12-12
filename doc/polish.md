# Polish 查询体系指南

本文档介绍 Modddel 框架的核心查询机制——Polish（波兰表达式）查询体系，包括表达式语法、查询配置和数据查询方法。

---

## 一、波兰表达式语法

### 1.1 基本结构

每个表达式由 **字段名**、**操作符**、**值** 三部分组成，用圆括号包裹：

```text
(字段名 操作符 值)
```
示例：

```text
(name eq '张三')
(age gt 18)
(status in 1,2,3)
```
### 1.2 操作符一览

| 操作符 | 含义 | 对应 SQL | 值格式示例 |
|--------|------|----------|-----------|
| `eq` | 等于 | `=` | `'张三'`、`100`、`true` |
| `not_eq` | 不等于 | `!=` | `'张三'`、`100` |
| `gt` | 大于 | `>` | `18`、`3.14` |
| `gte` | 大于等于 | `>=` | `18` |
| `lt` | 小于 | `<` | `100` |
| `lte` | 小于等于 | `<=` | `100` |
| `in` | 包含于列表 | `IN` | `1,2,3` 或 `'a','b','c'` |
| `not_in` | 不包含于列表 | `NOT IN` | `1,2,3` |
| `like` | 模糊匹配 | `LIKE` | `'张'`（自动生成 `%张%`） |
| `not_like` | 模糊排除 | `NOT LIKE` | `'张'` |
| `is` | 为空 | `IS` | 只能接 `null` |
| `is_not` | 不为空 | `IS NOT` | 只能接 `null` |
| `similar` / `similar_0.7` | 向量相似度检索 | 转为向量距离查询 | `(content similar '文本')`，后缀为权重（默认 1.0） |
| `has` / `not_has` | 关系存在判断 | 子查询 EXISTS | `(roles has 1,2)` |

### 1.3 值的类型

| 类型 | 写法 | 说明 |
|------|------|------|
| 字符串 | `'张三'` | 单引号包裹 |
| 整数 | `100` | 直接写数字 |
| 浮点数 | `3.14` | 带小数点 |
| 布尔 | `true` / `false` | 小写 |
| 空值 | `null` | 仅用于 `is` / `is_not` |
| 数字列表 | `1,2,3` | 逗号分隔，用于 `in`/`not_in` |
| 字符串列表 | `'a','b','c'` | 逗号分隔，每项加单引号 |

### 1.4 逻辑运算符

#### AND（与）——隐式连接

多个表达式直接并列书写，默认为 AND 关系：

```text
(name eq '张三')(age gt 18)
```
等价 SQL：`name = '张三' AND age > 18`

也可以使用显式前缀写法：

```text
and(name eq '张三')(age gt 18)
```
#### OR（或）

**前缀写法**（必须）：

```text
or(name eq '张三')(age gt 18)
```
**中缀写法**（错误，不兼容）：

```text
(name eq '张三')or(age gt 18)
```
#### NOT（非）

```text
not(name eq '张三')
```
#### 组合示例

```text
or (delAt eq '1970-01-01 00:00:00.000')(delAt not_eq '1970-01-01 00:00:00.000')
(userPrivileges.roleId eq ${roleId})
(status eq ${status})
```
以上表达式中：前两行通过 `or` 组合（处理逻辑删除），后面两行与前面形成隐式 AND。

> **delAt 哨兵值语义**：逻辑删除字段 `delAt` 在数据库中为 `NOT NULL`，存活记录固定为哨兵值 `1970-01-01 00:00:00.000`（对应常量 `Tools.NOT_DEL_TIME` / `Tools.NOT_DEL_STR`），已删除记录为删除时刻 `NOW(3)`。
> 因此**禁止** `(delAt is null)` / `(delAt is_not null)` 写法（解析期直接报错）：查存活用 `(delAt eq '1970-01-01 00:00:00.000')`，查已删除用 `(delAt not_eq '1970-01-01 00:00:00.000')`。
> 常规查询无需显式处理 delAt，框架会自动追加存活过滤；裸 SQL（query/exeDML）同样需用 `del_at = '1970-01-01 00:00:00.000'` 而非 `is null`。

### 1.5 占位符

当表达式的值需要在运行时动态替换时，使用 `${变量名}` 语法：

| 写法 | 说明 | 适用场景 |
|------|------|---------|
| `${varName}` | 数值型占位符 | 数字、布尔等 |
| `'${varName}'` | 字符串型占位符 | 字符串值 |
| `${ids}` | 列表型占位符 | `in`/`not_in` 的数字列表 |
| `'${ids}'` | 字符串列表型占位符 | `in`/`not_in` 的字符串列表 |

占位符通过 `build()` 方法替换为实际值：

```java
var polish = new PolishNotation("(name eq '${name}')(age gt ${age})");
var built = polish.build(Map.of("name", "张三", "age", 18));
```
### 1.6 恒真占位符 `(1 eq 1)`

当条件可能为空时，可以用 `(1 eq 1)` 作为恒真占位符，它在以下环节会被特殊处理：

- **字段存在性校验**：跳过对字段 `"1"` 的检查
- **SQL 生成**：输出 `1 = 1`
- **内存匹配**：直接返回 `true`

典型场景——动态条件拼接前的初始化：

```java
var polish = new PolishNotation("(1 eq 1)");
if (name != null) {
    polish.addToSelfAnd(new PolishNotation("(name eq '${name}')").build(Map.of("name", name)));
}
```
### 1.7 空白字符

解析器会将换行符 `\n`、回车符 `\r`、制表符 `\t` 统一视为空格处理，因此表达式可以跨行书写以提高可读性：

```java
var polish = Polish.of("""
    or (delAt eq '1970-01-01 00:00:00.000')(delAt not_eq '1970-01-01 00:00:00.000')
    (status eq ${status})
    (account.id like ${accountId})
    """);
```
---

## 二、PolishNotation 核心 API

`PolishNotation` 是表达式的核心操作类，负责解析、拼接、SQL 生成和内存匹配。

### 2.1 创建

```java
// 从字符串解析
var polish = new PolishNotation("(name eq '张三')(age gt 18)");

// 使用工具类快捷创建
var polish = Polish.of("(name eq '张三')");

// 创建并立即替换占位符
var polish = Polish.of("(name eq '${name}')", Map.of("name", "张三"));
var polish = Polish.of("(name eq '${name}')", modddelInstance);

// 空构造（后续通过 addToSelf* 拼接）
var polish = new PolishNotation();

// 基于单个表达式对象创建
var polish = new PolishNotation(new PolishExpression("name", JudgeSymbol.EQ, "张三", ValueType.STRING));
```
### 2.2 表达式拼接

| 方法 | 说明 |
|------|------|
| `addToSelfAnd(PolishNotation)` | 将另一个表达式以 AND 关系拼接到当前表达式 |
| `addToSelfOr(PolishNotation)` | 将另一个表达式以 OR 关系拼接到当前表达式 |
| `addToSelfNot()` | 对当前表达式取反（NOT） |

> **注意**：传入的 `PolishNotation` 不能为空（rootNode 为 null），否则抛出异常。调用前请先判空。

```java
var base = new PolishNotation("(status eq 1)");
var extra = new PolishNotation("(name eq '${name}')").build(Map.of("name", name));
base.addToSelfAnd(extra);
```
### 2.3 占位符替换

| 方法 | 说明 |
|------|------|
| `build(Map<String, Object>)` | 返回副本，替换所有占位符（值为 null 也会替换） |
| `build(Modddel)` | 同上，但接受模型对象，自动转为 Map |
| `buildIgnoreNull(Map)` | 返回副本，仅替换非 null 的占位符 |
| `buildIgnoreNull(Modddel)` | 同上，但接受模型对象 |

> `build` 系列方法均返回**新的副本**，不会修改原对象。

### 2.4 SQL 生成

```java
var polish = new PolishNotation("(name eq '张三')(age gt 18)");
String sql = polish.getWhereSql();
// 输出: name = '张三' and age > 18
```
> `getWhereSql()` **不会**拼接 `WHERE` 关键字，只输出条件片段。空表达式返回 `1 = 1`。

### 2.5 内存匹配

```java
var polish = new PolishNotation("(name eq '张三')(age gt 18)");
boolean match = polish.test(someObject);  // 通过反射调用 getter 匹配
```
空表达式 `test()` 始终返回 `true`。

### 2.6 其他方法

| 方法 | 说明 |
|------|------|
| `containsField(String)` | 判断表达式中是否包含指定字段 |
| `getField(String, JudgeSymbol)` | 获取指定字段和操作符的值 |
| `getExpression(String, JudgeSymbol)` | 获取匹配的 `PolishExpression` 对象 |
| `forEachExpression(Consumer)` | 遍历所有叶子表达式 |
| `checkFieldExists(IReadOnlyDefine)` | 校验表达式中的字段是否都在模型定义中存在 |
| `copy()` | 深拷贝当前表达式 |
| `similar(fieldOrSource, value[, weight])` | 追加向量相似度检索条件（需模型字段标注 `@VectorField` 且启用嵌入模型） |
| `embedding(Function)` | 为相似检索提供自定义编码函数（字段文本 → 向量） |

---

## 三、PolishConfig 查询配置

`PolishConfig` 用于配置查询的分页、字段和排序，支持链式调用。

### 3.1 创建方式

```java
// 默认配置：从第 0 条开始取 20 条
PolishConfig.of();

// 指定分页：从第 from 条开始取 size 条
PolishConfig.of(from, size);

// 取全部数据
PolishConfig.all();

// 使用工具类
Polish.cfg();           // 等同 PolishConfig.of()
Polish.cfg(0, 50);      // 等同 PolishConfig.of(0, 50)
Polish.all();           // 等同 PolishConfig.all()
```
### 3.2 链式配置

```java
PolishConfig.of(0, 20)
    .fields("id,name,age")          // 查询字段
    .sort("createTime", true)       // 按创建时间降序
    .sort("name", false);           // 再按名称升序
```
### 3.3 分页

| 方法 | 说明 |
|------|------|
| `PolishConfig.of(from, size)` | 静态创建，指定起始位置和数量 |
| `limit(from, size)` | 实例方法，重新设置分页参数 |
| `PolishConfig.all()` | 获取全部数据（size = Integer.MAX_VALUE） |

> `from` 是从 0 开始的数据偏移量，不是页码。

### 3.4 查询字段

| 方法 | 说明 |
|------|------|
| `fields(String)` | 逗号分隔的字段字符串 |
| `fields(List<String>)` | 字段列表 |
| `fields(PolishFields)` | 直接传入 PolishFields 对象 |

### 3.5 排序

```java
.sort("字段名", true)   // true = 降序（默认）
.sort("字段名", false)  // false = 升序
```
可链式调用多次 `sort()`，排序优先级从前到后递增（最后添加的优先级最高）。

> `desc` 传 `null` 时默认按降序处理。

---

## 四、PolishFields 查询字段

`PolishFields` 用于精确控制查询返回的字段，支持**直接字段**和**级联字段**。

### 4.1 创建

```java
// 逗号分隔多个字段
new PolishFields("id,name,age");

// 使用工具类
Polish.fs("id,name,age");

// 从 List 创建
new PolishFields(List.of("id", "name", "age"));
```
### 4.2 级联字段（点号语法）

当查询的字段涉及关联模型时，使用 `.` 连接：

```java
// 查询当前模型的 id、name，以及关联模型 account 的 id 和 name
new PolishFields("id,name,account.id,account.name");
```
解析后：
- **直接字段**：`id`、`name`、`account`
- **级联字段**：`account` → `id`、`name`

### 4.3 通配符 `*`

使用 `*` 代表模型的所有默认字段：

```java
new PolishFields("*,account.id");
```
`*` 会在查询时通过 `resolve(IReadOnlyDefine)` 方法展开为模型的 `defaultFields`。

### 4.4 常用静态常量

```java
Polish.ID_ONLY   // 仅查询 id 字段
Polish.ALL       // null，表示不限制字段（查询全部）
```
---

## 五、Modddel 查询方法

所有模型类继承自 `Modddel<T>`，提供以下查询方法：

### 5.1 方法一览

| 方法 | 说明 |
|------|------|
| `selectById(String id, String fields)` | 根据 ID 查询单条记录 |
| `selectByIds(List<String> ids, String fields)` | 根据 ID 列表查询多条记录 |
| `selectOne(PolishNotation polish, PolishFields fields)` | 根据条件查询单条记录 |
| `select(PolishNotation polish, PolishConfig config)` | **核心方法**——根据条件和配置查询列表 |
| `selectList(T param, PolishConfig config)` | 根据模型对象作为条件查询列表 |
| `count(PolishNotation polish)` | 统计符合条件的记录数 |

### 5.2 HTTP 入口方法

以下方法由框架 HTTP 层调用，会自动补充默认字段等处理：

| 方法 | 说明 |
|------|------|
| `httpSelectByIds(ids, fields)` | fields 为 null 时自动使用默认字段 |
| `httpSelect(polish, config)` | config 中字段为空时自动使用默认字段 |
| `httpSelectList(param, config)` | 同上 |
| `httpCount(polish)` | 直接委托给 `count()` |

### 5.3 使用示例

#### 基础查询

```java
// 查询所有 status=1 的记录，取前 20 条，只返回 id 和 name
var polish = new PolishNotation("(status eq 1)");
var config = PolishConfig.of().fields("id,name");
List<T> list = this.select(polish, config);
```
#### 带占位符的动态查询

```java
var polish = Polish.of("(name like '${name}')(status eq ${status})",
    Map.of("name", "张", "status", 1));
var config = PolishConfig.of(0, 50)
    .fields("id,name,status")
    .sort("createTime", true);
List<T> list = this.select(polish, config);
```
#### 分页查询

```java
int pageNo = 1;
int pageSize = 20;
var polish = new PolishNotation("(status eq 1)");
Long total = this.count(polish);
if (total == 0) {
    return Collections.emptyList();
}
var config = PolishConfig.of((pageNo - 1) * pageSize, pageSize)
    .fields("id,name")
    .sort("id", false);
List<T> list = this.select(polish, config);
```
#### 动态条件拼接

```java
var polish = new PolishNotation();

if (!Tools.isEmpty(name)) {
    polish.addToSelfAnd(
        new PolishNotation("(name like '${name}')").build(Map.of("name", name))
    );
}
if (!Tools.isEmpty(status)) {
    polish.addToSelfAnd(
        new PolishNotation("(status eq ${status})").build(Map.of("status", status))
    );
}

var config = PolishConfig.of().fields("id,name,status");
List<T> list = this.select(polish, config);
```
#### 查询单条

```java
var polish = new PolishNotation("(code eq 'A001')");
T record = this.selectOne(polish, Polish.fs("id,name,code"));
```
#### 使用恒真占位符简化空条件

```java
// 当条件可能为空时，用 (1 eq 1) 避免空表达式
var polish = new PolishNotation("(1 eq 1)");
if (keyword != null) {
    polish.addToSelfAnd(
        new PolishNotation("(name like '${kw}')").build(Map.of("kw", keyword))
    );
}
// polish 始终有效，无需判空
```
---

## 六、Polish 工具类

`Polish` 类提供了常用对象的快捷创建方法：

| 方法 | 等价写法 |
|------|---------|
| `Polish.of("(name eq '张三')")` | `new PolishNotation("(name eq '张三')")` |
| `Polish.of("(name eq '${n}')", modddel)` | `new PolishNotation("...").build(modddel)` |
| `Polish.of("(name eq '${n}')", map)` | `new PolishNotation("...").build(map)` |
| `Polish.fs("id,name")` | `new PolishFields("id,name")` |
| `Polish.cfg()` | `PolishConfig.of()` |
| `Polish.cfg(0, 50)` | `PolishConfig.of(0, 50)` |
| `Polish.all()` | `PolishConfig.all()` |
| `Polish.ID_ONLY` | `new PolishFields("id")` |
| `Polish.ALL` | `null` |

---

## 七、常见注意事项

1. **`getWhereSql()` 不包含 `WHERE` 关键字**——调用方需自行拼接。
2. **`addToSelfOr` / `addToSelfAnd` 不接受空表达式**——传入空的 `PolishNotation` 会抛异常，调用前请先判空。
3. **`build()` 返回新副本**——原对象不会被修改，可以安全地复用模板表达式。
4. **`like` 操作符自动添加 `%`**——值 `'张'` 会生成 `like '%张%'`，无需手动加通配符。
5. **空表达式 `getWhereSql()` 返回 `1 = 1`**，`test()` 返回 `true`——空条件不会报错。
6. **排序的 `desc` 参数**：`true` = 降序，`false` = 升序，`null` = 默认降序。
7. **`PolishFields` 中的 `*`** 仅展开当前层的默认字段，不处理级联中的 `*`。



