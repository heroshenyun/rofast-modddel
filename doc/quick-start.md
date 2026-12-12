# Modddel 框架快速启动指南

> Modddel 是一套基于 Spring Boot 的快速业务开发框架。通过注解驱动模型定义，自动完成建表、CRUD 接口生成、权限控制、国际化等工作，让开发者专注于业务逻辑本身。

---

## 1. 环境要求

| 项目       | 版本/要求           |
|------------|---------------------|
| JDK        | 17+（21 兼容，字节码按 17 编译） |
| Spring Boot| 3.5.x（构建基线）；4.0.x 已实测编译与全量单测通过 |
| 数据库     | MariaDB / MySQL     |
| Redis      | 用于 ID 生成、缓存  |
| 构建工具   | Maven               |

> 本库以 BOM import 方式管理 Spring 版本，不锁定消费方：应用自己的 Spring Boot 4 / JDK 21 环境会覆盖传递依赖版本。若启用可选的负载均衡能力，Spring Cloud 需选用与 Boot 版本配套的系列（Boot 3.5 → 2025.0.x，Boot 4.0 → 2025.1.x）。

---

## 2. Maven 依赖引入

```xml
<dependency>
    <groupId>io.gitee.heroshenyun</groupId>
    <artifactId>rofast-modddel</artifactId>
    <version>3.0.0</version>
</dependency>
```

> 3.0.0 尚未发布到 Maven Central 前，可先 `mvn install` 到本地仓库，或拉取源码构建后引用。
---

## 3. 项目启动配置

### 3.1 启动类扫描

必须将 `com.rofast.boot` 纳入 Spring Boot 扫描范围：

```java
@SpringBootApplication(scanBasePackages = {"com.yourpackage", "com.rofast.boot"})
public class YourApplication {
public static void main(String[] args) {
SpringApplication.run(YourApplication.class, args);
}
}
```
### 3.2 模型扫描注册

通过实现 `ApplicationRunner`，调用 `ModddelBootstrap` 扫描你的模型包路径：

```java
@Component
public class ModddelRunner implements ApplicationRunner {
@Autowired
private IModddelEnvironment modddelEnvironment;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ModddelBootstrap.build()
            .scan("com.yourpackage.modddels")  // 扫描模型所在包
            .start(modddelEnvironment);
    }
}
```
> **核心原理**：框架在启动时会扫描指定包下所有带 `@DomainEntity` / `@ValueObject` 注解的类，自动建表、注册接口、初始化数据。

### 3.3 application.yml 关键配置

```yaml
modddels:
  service: my-service                # 服务名称，接口 URL 前缀（如 /my-service/modddels/...）
  auth: true                         # 全局鉴权开关
  jwt:
    user: admin                      # JWT 签发用户标识
    secret: your_secret              # JWT 密钥
  snowflake:
    worker-id: -1                    # 雪花ID workerId，多实例需各不相同
  structure:
    check: true                      # 启动时检查表结构与模型是否一致
    mismatch-action: warn            # 不一致策略：warn（警告）/ fail（抛异常）
```
> 完整配置参见 [config.md](config.md)

---

## 4. 模型创建（核心）

Modddel 的模型分为以下几类：

| 基类                        | 用途                         | 是否有数据库表 |
|-----------------------------|------------------------------|---------------|
| `DbModddel<T>`              | 普通数据库模型               | ✅            |
| `DbModddelWithRedis<T>`     | 数据库模型 + Redis 缓存      | ✅            |
| `TreeDbModddel<T>`          | 树形结构数据库模型（含父子） | ✅            |
| `ValueObjectModddel<T>`     | 值对象（无表，用于参数/接口） | ❌            |
| `RemoteModddel<T>`          | 远程调用模型（对接外部服务）  | ❌            |

### 4.1 定义一个基本模型

```java
@Data
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@AllArgsConstructor
@Authorize
@DomainEntity(name = "项目", code = "project")
public class Project extends DbModddel<Project> {

    @Id(name = "项目ID", from = IdSource.REDIS_INCR)
    private String id;

    @StringField(name = "项目名称", notEmpty = true)
    private String name;

    @StringField(name = "项目描述")
    private String description;

    @Override
    public void runAfterRegister() {
        super.initStructure();  // 自动建表/检查表结构
    }
}
```
**三步走**：
1. 继承 `DbModddel<T>`（或带 Redis 版本）
2. 加 `@DomainEntity(name, code)` 注解
3. 在 `runAfterRegister()` 中调用 `super.initStructure()` 建表

### 4.2 模型注册流程

框架通过 `ModddelBootstrap.scan()` 扫描包路径，自动发现所有 `@DomainEntity` 和 `@ValueObject` 标注的类。每个模型在注册时会：
1. 根据字段注解自动创建/校验数据库表
2. 根据 `code` 属性自动生成 RESTful API 路径（`/{service}/modddels/{code}`）
3. 自动注册标准 CRUD 接口（GET/POST/PUT/DELETE）

---

## 5. 注解详解

### 5.1 类级注解

| 注解               | 作用                                                                 |
|--------------------|----------------------------------------------------------------------|
| `@DomainEntity`    | **必须**。声明一个领域实体模型。`name`=中文名，`code`=API路径编码（kebab-case） |
| `@ValueObject`     | 声明一个值对象（无数据库表），用于 DTO、接口定义等                     |
| `@Authorize`       | 启用接口权限控制。可配置 `update = AuthOption.FORBIDDEN` 禁止更新操作  |
| `@LogicDelete`     | 启用逻辑删除。`@LogicDelete(false)` 表示不使用逻辑删除（物理删除）     |

```java
// 禁止通过 HTTP 接口更新
@Authorize(update = AuthOption.FORBIDDEN)

// 不使用逻辑删除，直接物理删除
@LogicDelete(false)
```
### 5.2 字段注解 —— 主键 @Id

```java
@Id(name = "项目ID", from = IdSource.REDIS_INCR)
private String id;
```
| 参数   | 说明                                                        |
|--------|-------------------------------------------------------------|
| `name` | 字段中文描述                                                 |
| `from` | ID 生成策略                                                  |

**IdSource 枚举值**：

| 值              | 说明                                        |
|-----------------|---------------------------------------------|
| `REDIS_INCR`    | Redis 自增 ID（有序递增，可配 prefix/padLength）        |
| `SNOWFLAKE`     | 雪花算法 ID（**默认**，分布式场景推荐）                |
| `DB_SEGMENT`    | DB 号段模式（可配 step 步长）                          |
| `EXTERNAL`      | 外部指定（由调用方传入，如账号ID、编码等）   |

### 5.3 字段注解 —— 数据类型字段

| 注解              | 对应 Java 类型  | 数据库类型       |
|-------------------|-----------------|------------------|
| `@StringField`    | `String`        | VARCHAR          |
| `@IntegerField`   | `Integer`       | INT              |
| `@LongField`      | `Long`          | BIGINT           |
| `@BooleanField`   | `Boolean`       | TINYINT(1)       |

**通用属性**：

| 属性           | 类型      | 说明                                              |
|----------------|-----------|---------------------------------------------------|
| `name`         | String    | **必填**。字段中文描述                             |
| `notEmpty`     | boolean   | 是否非空约束（插入时校验）                         |
| `selection`    | Class     | 枚举选择类，实现 `Selection` 接口，约束字段取值范围 |
| `defaultValue` | Object    | 默认值                                             |
| `useDefault`   | boolean   | 是否使用数据库默认值（框架管理，外部不可写入）      |
| `length`       | int       | VARCHAR 长度（默认255），可设为 `TEXT` 使用 TEXT |

**@StringField 的 selection 用法**：

```java
// 定义枚举实现 Selection 接口
public enum UserStatus implements Selection {
    ACTIVE, FORBIDDEN;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
            new SelectionItem(ACTIVE, "活跃可用"),
            new SelectionItem(FORBIDDEN, "封禁")
        );
    }
}

// 模型中使用
@StringField(name = "状态", selection = UserStatus.class, defaultValue = "ACTIVE")
private String status;
```
### 5.4 字段注解 —— 关系型字段

| 注解         | 关系     | 说明                                           |
|--------------|----------|------------------------------------------------|
| `@Many2One`  | 多对一   | 当前模型的多个记录对应目标模型的一个记录        |
| `@One2Many`  | 一对多   | 当前模型的一个记录对应目标模型的多个记录        |
| `@One2One`   | 一对一   | 当前模型的一个记录对应目标模型的一个记录        |

```java
// 多对一：多个 UserPrivilege 属于一个 Role
@Many2One(name = "角色", refKey = "roleId")
private Role role;

// 一对多：一个 User 有多个 UserPrivilege
@One2Many(name = "用户权限", refKey = "userId")
private List<UserPrivilege> userPrivileges;

// 一对一：一个 Account 对应一个 User
@One2One(name = "账号", refKey = "userId", owning = false)
private Account account;
```
| 属性      | 说明                                                    |
|-----------|---------------------------------------------------------|
| `name`    | 关系中文描述                                              |
| `refKey`  | **必填**。外键字段名（当前模型中存储对方 ID 的字段）      |
| `owning`  | 仅 `@One2One`，是否为关系拥有方（默认 true）             |

> **关系字段不建表**：关系字段（`@Many2One`/`@One2Many`/`@One2One` 标注的字段）不会生成数据库列，仅在查询时用于自动 JOIN 关联。外键列由对应的 `@StringField` 字段生成。

### 5.5 字段修饰注解

| 注解           | 作用                                                   |
|----------------|--------------------------------------------------------|
| `@NeverUpdate` | 该字段一旦写入后不可通过 HTTP 接口更新（保护创建时数据） |
| `@Comment`     | 为字段/方法添加注释说明，会体现在接口文档中              |
| `@I18n`        | 标记需要国际化的文本前缀                                |

```java
@NeverUpdate
@StringField(name = "所属项目ID", notEmpty = true)
private String projectId;  // 创建后不可修改
```
### 5.6 HTTP 接口注解

#### @WebInterface —— 声明自定义 HTTP 接口

在模型方法上添加此注解，框架会自动注册为 HTTP 接口并生成接口文档。

```java
@WebInterface(
    name = "分页获取用户项目概况",          // 接口名称
    method = RequestMethod.GET,            // HTTP 方法：GET / POST / PUT / DELETE / SSE / WS
    resp = RespFormat.LIST,                // 响应格式：LIST / DATA / NONE
    paramDesc = "_pageSize,_pageNo,_sort", // 参数说明（逗号分隔或 JSON 数组）
    paramExample = "?_pageSize=20",        // 参数示例
    respDesc = "id,name,description"       // 响应字段说明
)
```
**RespFormat 枚举**：

| 值     | 说明                         |
|--------|------------------------------|
| `LIST` | 返回列表（带分页信息）       |
| `DATA` | 返回单个对象                  |
| `NONE` | 不返回数据（仅返回操作状态） |

**paramDesc 两种写法**：

```java
// 写法1：逗号分隔（简单场景）
paramDesc = "name,mode,ownerId"

// 写法2：JSON 数组（需要详细描述时）
paramDesc = """
[{"field":"id", "type":"String", "name":"项目ID", "memo":"必填"}]
"""
```
#### @WebAuth —— 接口鉴权

```java
// 默认：需要登录鉴权（checkType=LOGIN，allowUser="jwt"，不限频）
@WebAuth

// 无需鉴权 + 限制每分钟请求次数
@WebAuth(checkType = AuthOption.NONE, limitPerMinute = 10)
```
| 属性              | 说明                                                        |
|-------------------|-------------------------------------------------------------|
| `checkType`       | 鉴权类型（NONE/LOGIN/SIGN/BOTH/INNER/FORBIDDEN），`NONE` 表示免鉴权 |
| `allowUser`       | 允许的用户身份类型，默认 `"jwt"`                             |
| `limitPerMinute`  | 每分钟请求频率限制，默认 `-1` 不限                           |

### 5.7 模型生命周期方法

模型类可以重写以下方法来拦截默认行为：

| 方法                  | 触发时机             | 典型用途                          |
|-----------------------|----------------------|-----------------------------------|
| `runAfterRegister()`  | 模型注册后           | 调用 `initStructure()` 建表       |
| `httpInsert(List<T>)` | HTTP POST 新增时     | 自定义新增前校验/数据填充          |
| `httpUpdate(List<T>)` | HTTP PUT 更新时      | 自定义更新前校验/字段保护          |
| `httpDelete(List<String>)` | HTTP DELETE 删除时 | 自定义删除逻辑（级联删除等）     |
| `insert(List<T>)`     | 编程式插入时         | 数据预处理（如密码加密）           |
| `select(...)`         | 查询时               | 结果后处理（如隐藏敏感字段）       |
| `delete(List<String>)`| 编程式删除时         | 级联删除逻辑                       |

**示例：自定义新增逻辑**

```java
@Override
public List<String> httpInsert(List<Project> t) {
    // 自动填充当前用户ID为归属人
    t.forEach(i -> i.setOwnerId(Tools.toLong(ThreadLocalTools.getUserId())));
    return super.httpInsert(t);
}
```
**示例：事务操作**

```java
Transaction.execute(a -> {
    this.insert(param);
    env(Account.class).insert(account);
    env(UserPrivilege.class).insert(privileges);
});
```
---

## 6. 值对象（ValueObject）

值对象不对应数据库表，用于：
- **DTO 参数封装**：接口入参/出参的结构化定义
- **API 文档注册**：通过 `ServiceApi` 接口集中管理 API 文档
- **业务逻辑封装**：如邮件发送器等无状态服务

```java
@ValueObject(name = "用户DTO", code = "user-dto")
public class UserDTO extends ValueObjectModddel<UserDTO> {
    @StringField(name = "角色ID")
    private String roleId;

    @StringField(name = "状态", selection = UserStatus.class)
    private String status;
}
```
### 6.1 ServiceApi —— API 文档集中注册

```java
@ValueObject(name = "项目接口", code = "biz-api")
public class ProjectBizApi extends ValueObjectModddel<ProjectBizApi> implements ServiceApi {
    @Override
    public List<ModddelApi> serviceApi() {
        return List.of(
            ModddelApi.builder()
                .path("/modddels/project/search")
                .httpMethod(RequestMethod.GET.name())
                .name("【项目】 分页查询")
                .type(ApiType.CUSTOMIZED.name())
                .build()
        );
    }
}
```
**ApiType 枚举**：

| 值           | 说明                       |
|--------------|----------------------------|
| `INNER`      | 框架自动生成的标准 CRUD 接口 |
| `CUSTOMIZED` | 开发者自定义的业务接口      |
| `SELF_DEFINED` | 完全自定义（如文件上传）   |

### 6.2 RemoteModddel —— 远程服务调用

用于对接外部服务，封装远程 HTTP 调用：

```java
@ValueObject(name = "邮件发送器", code = "union-mail-sender")
public class UnionMailSender extends RemoteModddel<UnionMailSender> {
    @Override
    protected String gainRemoteUrl() {
        return SpringUtils.getProperty("mail.partner.url");
    }

    @Override
    protected HttpHeaders gainHeader(String api, Object param) {
        // 构建鉴权请求头
    }
}
```
---

## 7. 初始数据（InitData）

通过实现 `InitData<T>` 接口，在模型注册时自动初始化种子数据：

```java
public class UserData implements InitData<User> {
    @Override
    public List<User> justInsert() {
        // 仅在表为空时执行
        return List.of(
            User.builder().id("-1").name("jwt").build()
        );
    }

    @Override
    public List<User> insertOrUpdate() {
        // 每次都执行 insert or update
        return null;
    }
}

// 在 runAfterRegister 中调用
@Override
public void runAfterRegister() {
    super.initStructure();
    super.initData(new UserData());  // 初始化种子数据
}
```
---

## 8. 波兰表达式（Polish Notation）简述

框架使用波兰表达式构建查询条件，替代手写 SQL：

```java
// 基础查询
var polish = Polish.of("(ownerId eq " + userId + ")");

// 动态条件构建（参数为 null 时自动忽略该条件）
var polish = Polish.of(
    "(name like '${}') (mode eq '${}')"
).buildIgnoreNull(param);

// 分页 + 排序 + 字段投影
var config = PolishConfig.of(offset, pageSize)
    .fields("id,name,description")
    .sort("crtAt", true);

// 执行查询
Long total = this.count(polish);
var list = this.select(polish, config);
```
> 波兰表达式有独立的详细文档，此处不展开。

---

## 9. WebSocket 实时通信

框架内置 WebSocket 支持，通过 `@WebInterface` + `RequestMethod.WS` 统一注册，与 HTTP 接口共用模型体系。

### 9.1 开启 WebSocket

在 `application.yml` 中配置：

```yaml
modddels:
  ws:
    enabled: true                    # WebSocket 总开关
    auth:
      allow-users: admin,partner     # 允许建立连接的用户身份类型，逗号分隔（必填，缺失则握手失败）
```

开启后端点路径为 `/{service}/modddel-ws`（service 为空时为 `/modddel-ws`）。握手支持通过 query 参数传递 `token`/`userType`/`lang`/`tntId`（浏览器 WebSocket API 无法自定义请求头时的替代通道）。

### 9.2 消息协议

客户端与服务端通过 `rofast-ws` 多行文本帧协议通信（完整规范见 [websocket.md](websocket.md)）：

```text
rofast-ws json 15
ask cli_12345678 pending
project.getDetail
{"id":"123"}
```
| 要素 | 说明                                                          |
|------|---------------------------------------------------------------|
| 协议头 | `rofast-ws <content-type> <body-length>`，content-type：json/string/binary/none |
| 控制行 | `<type> <msgId> [pending\|end]`，type：`ask`/`answer`/`notice`/`ping`/`pong` |
| event | 路由事件，格式为 `modelCode.methodCode`，框架自动定位模型方法    |
| body  | 消息载荷，请求时为接口参数，响应时为由 `Result` 包裹的返回值     |

### 9.3 定义 WS 接口

在模型方法上使用 `@WebInterface` 注解，指定 `method = RequestMethod.WS`（方法名即 methodCode）：

```java
@WebInterface(name = "查询项目详情", method = RequestMethod.WS,
    paramDesc = "id", paramExample = "{\"id\":\"123\"}")
public Result<?> getDetail(ProjectParam param) {
    return Result.okWithObj(this.selectById(param.getId(), null));
}
```
### 9.4 服务端消息推送 API

通过 `env(IWsClients.class)` 获取推送能力：

| 方法                               | 用途                                       |
|------------------------------------|--------------------------------------------|
| `endAnswer(data)`                  | 回复当前请求并结束（自动从 ThreadLocal 取 sessionId/msgId） |
| `streamAnswer(data)`               | 流式回复的中间帧（一问多答，不结束）        |
| `notice(sessionId, event, data)`   | 向指定连接推送通知                          |
| `noticeToUser(userId, event, data)`| 向用户所有连接广播通知                      |
| `ask(sessionId, event, data, handler)` | 向客户端发起请求并等待回调              |

**使用示例**：

```java
@WebInterface(name = "订阅任务", method = RequestMethod.WS)
public Result<?> subscribe(SubscribeParam param) {
    var ws = env(IWsClients.class);

    // 回复当前请求
    ws.endAnswer(Result.notReturn());

    // 向指定用户推送通知（广播到该用户所有连接）
    ws.noticeToUser(param.getUserId(), "task.complete", Map.of("taskId", "001"));

    return Result.notReturn();
}
```
### 9.5 鉴权机制

| 层级   | 时机       | 机制                                                   |
|--------|------------|--------------------------------------------------------|
| 连接层 | 握手时     | 复用 `ModddelAuth` 完整鉴权（JWT/签名），失败则拒绝连接 |
| 消息层 | 每条消息   | `checkAccess`（数据权限）+ `AuthOption`（接口访问控制） |

### 9.6 集群部署

WebSocket 支持多实例部署，通过 MQ 实现跨节点消息路由：

- **单机模式**：MQ 未启用时，本节点直发正常工作，集群功能降级
- **集群模式**：MQ 启用后，消息自动通过 `ws:relay:session` / `ws:relay:user` 广播到所有节点
- 采用"连接即真相"模式，各节点只维护本地连接映射，无需全局状态同步

---

## 10. 常用工具类速查

| 工具类             | 用途                                     |
|--------------------|------------------------------------------|
| `Tools`            | 通用工具：`isEmpty`、`toLong`、`toInteger` 等 |
| `ThreadLocalTools` | 获取当前请求上下文：`getUserId()`、`getLang()` |
| `InjectTools`      | `reflectRespDesc()` 反射获取 respDesc、`sqlField()` 安全字段注入 |
| `TokenUtils`       | JWT 生成与验证                            |
| `Transaction`      | 编程式事务管理                            |
| `Convertor`        | 对象转 Map 等格式转换                     |
| `DDLTools`         | DDL 语句拼接工具                          |

---

## 11. 项目目录结构建议

```text
modddels/
├── user/                    # 按业务领域分包
│   ├── User.java            # 模型定义
│   ├── Account.java
│   ├── support/             # 枚举、DTO 等辅助类
│   │   ├── UserStatus.java  # Selection 枚举
│   │   └── UserDTO.java     # 值对象 DTO
│   └── data/                # 初始数据
│       └── UserData.java    # InitData 实现
├── project/
│   ├── Project.java
│   └── ...
└── config/
└── ...
```
---

## 12. 快速上手 Checklist

1. ✅ 引入 `rofast-modddel` Maven 依赖
2. ✅ 启动类添加 `scanBasePackages` 包含 `com.rofast.boot`
3. ✅ 创建 `ModddelRunner`，调用 `ModddelBootstrap.build().scan().start()`
4. ✅ 配置 `application.yml` 中的数据库、Redis、JWT 密钥等
5. ✅ 创建模型类：继承 `DbModddel`，加 `@DomainEntity`，定义字段
6. ✅ 在 `runAfterRegister()` 中调用 `super.initStructure()` 建表
7. ✅ 启动项目，框架自动建表并注册标准 CRUD 接口
8. ✅ 在模型方法上添加 `@WebInterface` 自定义业务接口
9. ✅ 配置 `modddels.ws.enabled: true` 开启 WebSocket（可选）

启动后访问 `/{service}/modddels/{code}` 即可使用框架自动生成的增删改查接口。
