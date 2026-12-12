# rofast-modddel Excel 功能完整使用文档

## 📋 目录
1. [功能概述](#功能概述)
2. [快速开始](#快速开始)
3. [核心注解](#核心注解)
4. [API接口](#api接口)
5. [高级定制](#高级定制)
6. [最佳实践](#最佳实践)
7. [常见问题](#常见问题)

---

## 功能概述

rofast-modddel 框架基于 **EasyExcel** 提供了完善的Excel导入导出功能，主要特性包括：

✅ **自动映射**：基于模型字段自动生成表头和数据处理  
✅ **批量处理**：支持大数据量分批导入导出  
✅ **数据校验**：提供表头测试和数据测试功能  
✅ **灵活定制**：支持自定义列、自定义导入导出逻辑  
✅ **权限控制**：集成框架权限体系  
✅ **模板导出**：支持导出空模板供用户填写

---

## 快速开始

### 1. 启用Excel功能

在您的模型类上添加 `@ModddelExcel` 注解：

```java
@ModddelExcel(
    sheetName = "订单明细",  // Sheet名称
    sheetBatch = 100,        // 批量处理大小
    errorCounts = 10         // 最大错误记录数
)
public class OrderLine extends Modddel<OrderLine> {
    // 字段定义...
}
```


### 2. 基本使用

#### 导出数据
```bash
GET /modddels/{modelCode}/excel/export?polish=
```


#### 导出模板
```bash
GET /modddels/{modelCode}/excel/template
```


#### 导入数据
```bash
POST /modddels/{modelCode}/excel/importData
Content-Type: multipart/form-data
File: excel文件
```


#### 测试表头
```bash
POST /modddels/{modelCode}/excel/testHead
```

验证Excel表头是否能正确映射到模型字段

#### 测试数据
```bash
POST /modddels/{modelCode}/excel/testData
```

预览数据解析结果，显示无法映射的数据

---

## 核心注解

### @ModddelExcel

| 属性 | 类型 | 默认值 | 说明 |
|------|------|--------|------|
| sheetName | String | "0" | Excel工作表名称，"0"表示第一个sheet |
| sheetBatch | int | 100 | 批量处理的数据条数 |
| errorCounts | int | 10 | 测试模式下允许的最大错误数 |

**使用位置**：模型类（继承自 `Modddel` 的类）

---

## API接口详解

### 接口列表

| 接口路径 | 方法 | 功能 | 权限配置 |
|---------|------|------|---------|
| `/{modelCode}/excel/importData` | POST | 导入Excel数据 | `Authorize.excelImport()` |
| `/{modelCode}/excel/testHead` | POST | 测试表头映射 | `Authorize.excelImport()` |
| `/{modelCode}/excel/testData` | POST | 测试数据解析 | `Authorize.excelImport()` |
| `/{modelCode}/excel/export` | GET | 导出Excel数据 | `Authorize.excelExport()` |
| `/{modelCode}/excel/template` | GET | 导出空模板 | `Authorize.excelExport()` |

### 权限配置示例

```java
@Authorize(
    excelImport = AuthOption.LOGIN,  // 导入需要登录
    excelExport = AuthOption.LOGIN   // 导出需要登录
)
@AllowUser(
    excelImport = {"jwt", "operator"},  // 允许导入的用户
    excelExport = {"jwt", "viewer"}     // 允许导出的用户
)
@ModddelExcel(sheetName = "订单明细")
public class OrderLine extends Modddel<OrderLine> {
    // ...
}
```


### 波兰表达式筛选

导出时可以使用波兰表达式筛选数据：

```bash
GET /modddels/orderLine/excel/export?polish=eq status 1
```


---

## 高级定制

### 1. 自定义导出列

重写 `excelExportColumns` 方法添加自定义列：

```java
@Override
public void excelExportColumns(Map<String, ModddelField> allFields, List<KeyValue> columns) {
    // 调用父类方法，默认会移除审计字段（创建人、更新人等）
    super.excelExportColumns(allFields, columns);
    
    try {
        // 添加自定义计算列
        columns.add(new KeyValue("总金额", getClass().getMethod("getTotalAmount")));
        columns.add(new KeyValue("呆毛", getClass().getMethod("getDemo")));
    } catch (NoSuchMethodException e) {
        throw new RuntimeException(e);
    }
}

// 对应的getter方法
@Comment("总金额")
public BigDecimal getTotalAmount() {
    return this.quantity.multiply(this.price);
}

public String getDemo() {
    return "自定义值";
}
```


**注意**：
- `columns` 参数中的每个 `KeyValue` 包含：列名 + 无参getter方法
- 可以移除不需要的列：`columns.removeIf(kv -> kv.key().equals("某列"))`
- 可以调整列顺序

### 2. 自定义导出单元格值

重写 `excelExportGetter` 方法自定义每个单元格的值：

```java
@Override
public Object excelExportGetter(KeyValue column, Object value) {
    // 针对特定列进行特殊处理
    if ("状态".equals(column.key())) {
        return value != null ? (value.equals(1) ? "已审核" : "未审核") : "";
    }
    
    // 计算列
    if ("总金额".equals(column.key())) {
        return this.quantity.multiply(this.price);
    }
    
    // 默认返回脚手架给出的值
    return value;
}
```


**优先级**：`excelExportGetter` > getter方法

### 3. 自定义导入列映射

重写 `excelImportColumns` 方法处理未自动映射的列：

```java
@Override
public void excelImportColumns(
    List<Map.Entry<Integer, String>> unMapColumnEntries, 
    Map<String, ModddelField> fieldMap, 
    Map<Integer, ModddelField> numMapField) {
    
    // unMapColumnEntries: 未自动映射的列（索引, 列名）
    // fieldMap: 模型所有字段映射
    // numMapField: 数字索引到字段的映射（可修改）
    
    for (var entry : unMapColumnEntries) {
        Integer index = entry.getKey();
        String columnName = entry.getValue();
        
        // 根据列名手动映射字段
        if ("客户名称".equals(columnName)) {
            numMapField.put(index, fieldMap.get("customerName"));
        } else if ("产品编号".equals(columnName)) {
            numMapField.put(index, fieldMap.get("productCode"));
        }
    }
}
```


### 4. 自定义导入字段设置

重写 `excelImportSetter` 方法处理特殊字段的导入：

```java
@Override
public boolean excelImportSetter(Integer index, String columnName, String value) {
    // 针对特定列进行自定义处理
    if ("状态".equals(columnName)) {
        this.status = "已审核".equals(value) ? 1 : 0;
        return true; // 返回true表示已处理，框架不再调用默认setter
    }
    
    if ("日期".equals(columnName)) {
        try {
            this.createDate = LocalDate.parse(value, DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        } catch (Exception e) {
            this.createDate = null;
        }
        return true;
    }
    
    return false; // 返回false表示未处理，框架会调用默认setter
}
```


**执行顺序**：`excelImportSetter` > 默认setter

### 5. 自定义导入逻辑

重写 `excelImport` 方法自定义数据导入行为：

```java
@Override
public void excelImport(List<OrderLine> datas) {
    // 方式1：直接插入（默认行为）
    insert(datas);
    
    // 方式2：自定义业务逻辑
    // for (OrderLine data : datas) {
    //     // 数据校验
    //     if (data.getQuantity() == null || data.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
    //         throw new BusinessException("数量必须大于0");
    //     }
    //     // 业务处理
    //     data.setStatus(0); // 设置初始状态
    //     data.setCreator(getCurrentUser());
    // }
    // insert(datas);
    
    // 方式3：异步处理或消息队列
    // mqProducer.sendBatch(datas);
}
```


---

## 最佳实践

### 1. 字段命名规范

```java
@Comment("订单编号")  // Excel列名使用Comment注解
@StringField(name = "订单编号", length = 50)
private String orderNo;

@Comment("订单金额")
@CurrencyField(name = "订单金额")
private BigDecimal amount;
```


**规则**：
- Excel列名优先匹配字段的 `@Comment` 值
- 其次匹配 `@XxxField(name="xxx")` 的name属性
- 列名会自动去除首尾空格和换行符

### 2. 性能优化

```java
@ModddelExcel(
    sheetName = "大数据量表",
    sheetBatch = 500,   // 根据内存调整，建议100-1000
    errorCounts = 20
)
```


**建议**：
- 小数据量（<1000）：batch = 100
- 中等数据量（1000-10000）：batch = 500
- 大数据量（>10000）：batch = 1000，考虑分页导出

### 3. 数据校验策略

```java
@Override
public void excelImport(List<OrderLine> datas) {
    // 批量校验
    List<String> errors = new ArrayList<>();
    for (int i = 0; i < datas.size(); i++) {
        OrderLine data = datas.get(i);
        if (data.getOrderNo() == null || data.getOrderNo().isEmpty()) {
            errors.add("第" + (i + 1) + "行：订单编号不能为空");
        }
        if (data.getAmount() == null || data.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            errors.add("第" + (i + 1) + "行：金额必须大于0");
        }
    }
    
    if (!errors.isEmpty()) {
        throw new BusinessException(String.join("; ", errors));
    }
    
    // 校验通过后插入
    insert(datas);
}
```


### 4. 导入前测试流程

推荐用户在正式导入前先进行测试：

```
步骤1: 下载模板
GET /modddels/orderLine/excel/template

步骤2: 填写数据

步骤3: 测试表头（验证列名是否正确）
POST /modddels/orderLine/excel/testHead
如果返回空数组，说明表头完全匹配

步骤4: 测试数据（预览解析结果）
POST /modddels/orderLine/excel/testData
查看是否有无法解析的数据

步骤5: 正式导入
POST /modddels/orderLine/excel/importData
```


### 5. 处理复杂数据类型

```java
@Override
public boolean excelImportSetter(Integer index, String columnName, String value) {
    // 处理枚举类型
    if ("订单状态".equals(columnName)) {
        this.status = OrderStatus.fromLabel(value).getCode();
        return true;
    }
    
    // 处理日期格式
    if ("下单日期".equals(columnName)) {
        if (value != null && !value.isEmpty()) {
            try {
                this.orderDate = LocalDate.parse(value.trim(), 
                    DateTimeFormatter.ofPattern("yyyy-MM-dd"));
            } catch (Exception e) {
                try {
                    this.orderDate = LocalDate.parse(value.trim(), 
                        DateTimeFormatter.ofPattern("yyyy/MM/dd"));
                } catch (Exception ex) {
                    throw new BusinessException("日期格式错误，请使用 yyyy-MM-dd 或 yyyy/MM/dd");
                }
            }
        }
        return true;
    }
    
    // 处理关联对象
    if ("客户名称".equals(columnName)) {
        Customer customer = customerRepository.findByName(value);
        if (customer != null) {
            this.customerId = customer.getId();
        }
        return true;
    }
    
    return false;
}
```


---

## 常见问题

### Q1: 为什么提示"模型没有使用@ModddelExcel注解"？

**A**: 必须在模型类上添加 `@ModddelExcel` 注解才能使用导入导出功能。

```java
@ModddelExcel(sheetName = "订单明细")
public class OrderLine extends Modddel<OrderLine> {
    // ...
}
```


### Q2: 导出的Excel包含太多系统字段怎么办？

**A**: 重写 `excelExportColumns` 方法移除不需要的列：

```java
@Override
public void excelExportColumns(Map<String, ModddelField> allFields, List<KeyValue> columns) {
    super.excelExportColumns(allFields, columns); // 默认移除审计字段
    
    // 额外移除其他字段
    columns.removeIf(kv -> kv.key().equals("备注"));
    columns.removeIf(kv -> kv.key().equals("内部编码"));
}
```


### Q3: 导入时某些列无法识别怎么办？

**A**: 检查以下几点：
1. Excel列名是否与 `@Comment` 或 `@XxxField(name="xxx")` 完全一致（不含空格）
2. 重写 `excelImportColumns` 手动映射
3. 使用 `testHead` 接口查看未映射的列

### Q4: 如何处理导入错误？

**A**:
- 使用 `testData` 接口预览错误数据
- 在 `excelImport` 中进行批量校验并抛出明确的错误信息
- 框架会在超过 `errorCounts` 限制时停止读取

### Q5: 导出大数据量时内存溢出怎么办？

**A**:
1. 减小 `sheetBatch` 值
2. 使用波兰表达式筛选数据
3. 考虑分批次导出或使用流式导出

### Q6: 能否导出多个Sheet？

**A**: 当前版本每个模型只支持一个Sheet。如需多Sheet，可以：
1. 分别导出不同模型
2. 使用 `ExcelService.writeToFile` 方法自定义多Sheet导出

### Q7: 导入时如何获取当前用户信息？

**A**: 在 `excelImport` 中可以通过线程上下文获取：

```java
@Override
public void excelImport(List<OrderLine> datas) {
    var currentUser = AuthService.getCurrentUser();
    for (OrderLine data : datas) {
        data.setCreator(currentUser.getId());
    }
    insert(datas);
}
```


---

## 注释位置建议

根据框架设计，建议在以下位置添加注释：

### 1. **@ModddelExcel 注解** → `com.rofast.boot.common.anno.ModddelExcel`

```java
/**
 * Excel导入导出配置注解
 * 
 * 使用此注解标记支持Excel操作的实体模型。
 * 框架会自动生成导入导出接口，并支持自定义列映射和数据处理逻辑。
 * 
 * @author Modddel Team
 * @since 1.0.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ModddelExcel {
    /**
     * Excel工作表名称
     * - "0" 表示使用第一个工作表
     * - 其他字符串将作为工作表名称
     */
    String sheetName() default "0";

    /**
     * 批量处理大小
     * 导入时每批处理的记录数，影响内存占用和处理效率
     * 建议值：小数据量100，大数据量500-1000
     */
    int sheetBatch() default 100;

    /**
     * 测试模式下的最大错误记录数
     * 超过此数量后停止读取，避免长时间等待
     */
    int errorCounts() default 10;
}
```


### 2. **Excel相关方法** → `com.rofast.boot.core.Modddel`

已在代码中存在，建议补充更详细的使用示例：

```java
/**
 * Excel导出列配置回调方法
 * 
 * <p>在导出Excel之前调用，用于自定义导出的列及其顺序。</p>
 * 
 * <h3>使用示例：</h3>
 * <pre>{@code
 * @Override
 * public void excelExportColumns(Map<String, ModddelField> allFields, List<KeyValue> columns) {
 *     // 1. 调用父类方法，移除审计字段
 *     super.excelExportColumns(allFields, columns);
 *     
 *     // 2. 移除不需要的列
 *     columns.removeIf(kv -> kv.key().equals("内部编码"));
 *     
 *     // 3. 添加自定义计算列
 *     try {
 *         columns.add(new KeyValue("总金额", getClass().getMethod("getTotalAmount")));
 *     } catch (NoSuchMethodException e) {
 *         throw new RuntimeException(e);
 *     }
 * }
 * }</pre>
 * 
 * @param allFields 模型中所有字段的映射表，key=字段编码，value=字段定义
 * @param columns 待导出的列列表，每个元素包含：列名 + 对应的无参getter方法
 *                可以直接修改此列表来调整导出内容
 */
public void excelExportColumns(Map<String, ModddelField> allFields, List<KeyValue> columns) {
    columns.removeIf(kv -> Tools.eq(kv.key(), "创建人ID", "创建人名称", "创建时间", 
                                    "更新人ID", "更新人名称", "更新时间", "删除时间"));
}
```


### 3. **Excel导入导出服务** → `com.rofast.boot.modddels.http.ModddelExcel`

```java
/**
 * Excel导入导出服务类
 * 
 * <p>基于EasyExcel实现，提供以下核心功能：</p>
 * <ul>
 *   <li>数据导出到Web响应流</li>
 *   <li>数据导出到文件</li>
 *   <li>从Web上传文件导入数据</li>
 *   <li>从本地文件导入数据</li>
 *   <li>表头映射测试</li>
 *   <li>数据解析测试</li>
 * </ul>
 * 
 * <h3>使用示例：</h3>
 * <pre>{@code
 * // 1. Web导出
 * @GetMapping("/export")
 * public void export(HttpServletResponse response) {
 *     excelService.writeToWeb(env, response, OrderLine.class, Polish.of("eq status 1"), false);
 * }
 * 
 * // 2. 文件导出
 * excelService.writeToFile(env, "D:/orders.xlsx", OrderLine.class, Polish.of(""));
 * 
 * // 3. Web导入
 * @PostMapping("/import")
 * public Result importExcel(MultipartFile file) {
 *     return excelService.readFromWeb(env, file, OrderLine.class);
 * }
 * }</pre>
 * 
 * @author Modddel Team
 * @since 1.0.0
 */
@Log4j2
@Service
@SuppressWarnings({"rawtypes","unchecked"})
public class ExcelService {
    // ...
}
```


### 4. **NoModelDataListener 类** → `com.rofast.boot.modddels.http.handler.NoModelDataListener`

```java
/**
 * Excel数据解析监听器
 * 
 * <p>继承自EasyExcel的AnalysisEventListener，负责：</p>
 * <ul>
 *   <li>解析Excel表头并建立字段映射</li>
 *   <li>逐行读取数据并转换为实体对象</li>
 *   <li>批量处理数据并调用导入方法</li>
 *   <li>收集未映射的列和问题数据</li>
 *   <li>支持测试模式（仅测试表头或数据）</li>
 * </ul>
 * 
 * <h3>工作流程：</h3>
 * <ol>
 *   <li>读取第一行作为表头，调用 buildFieldMap 建立映射</li>
 *   <li>调用模型的 excelImportColumns 方法补充自定义映射</li>
 *   <li>逐行读取数据，调用 buildEntity 构建实体</li>
 *   <li>累积到 BATCH_COUNT 条后，调用模型的 excelImport 方法批量处理</li>
 *   <li>全部解析完成后调用 doAfterAllAnalysed</li>
 * </ol>
 * 
 * <h3>测试模式：</h3>
 * <ul>
 *   <li>testHead=true: 仅解析表头，返回未映射的列</li>
 *   <li>testData=true: 解析数据但不出库，返回问题数据</li>
 *   <li>两者都=false: 正常导入模式</li>
 * </ul>
 * 
 * @param <T> 实体类型，必须继承自Modddel
 * @author Modddel Team
 * @since 1.0.0
 */
@Log4j2
public class NoModelDataListener<T extends Modddel> extends AnalysisEventListener<Map<Integer, String>> {
    // ...
}
```


### 5. **Authorize 和 AllowUser 注解中的Excel权限** → 对应注解类

```java
// 在 Authorize.java 中
/**
 * Excel数据导入接口的认证要求
 * 适用于：/excel/importData, /excel/testHead, /excel/testData
 */
AuthOption excelImport() default AuthOption.LOGIN;

/**
 * Excel数据导出接口的认证要求
 * 适用于：/excel/export, /excel/template
 */
AuthOption excelExport() default AuthOption.LOGIN;
```


---

## 总结

rofast-modddel 的Excel功能提供了从简单到复杂的完整解决方案：

🎯 **基础使用**：只需添加 `@ModddelExcel` 注解即可  
🔧 **中级定制**：重写5个回调方法满足大部分需求  
⚙️ **高级扩展**：结合 `ModddelExcel` 实现自定义导出逻辑

**关键要点**：
1. 表头名称必须与 `@Comment` 或字段name完全一致
2. 导入导出前务必进行测试（testHead + testData）
3. 大数据量场景注意调整 batch 大小
4. 充分利用5个回调方法进行定制化

---

希望这份文档能帮助您快速上手和使用框架的Excel功能！如有问题，请参考代码示例或查阅相关类的JavaDoc注释。