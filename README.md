# rofast-modddel

> 基于元数据的模型驱动 Java 后端快速开发框架 —— 运行时模型引擎，不是代码生成器。

[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.x-brightgreen.svg)]()

[English](README.en.md) | 中文

## 项目定位

rofast-modddel 是一套**以领域模型为核心驱动力**的 Java 后端框架，目标是将业务系统中 80% 的重复性工作（建表、CRUD 接口、权限校验、国际化、数据审计等）交由框架自动完成，让开发者只需关注 20% 的真正业务逻辑。

你在 Java 类上用注解声明模型，框架在启动时自动完成从 DDL 到 HTTP API 的全链路注册。一个 `@DomainEntity` 注解标注的类，同时就是：

- 数据库表定义（DDL 自动生成与结构校验）
- HTTP API 端点（CRUD 自动注册，无需编写 Controller / Service）
- 权限控制单元（`@Authorize` 声明式鉴权、数据规则行级过滤）
- 国际化资源（`@I18n` 运行时自动翻译）

## 核心能力

### 模型驱动与数据访问

| 能力 | 说明 |
|------|------|
| 模型驱动 | `@DomainEntity` / `@ValueObject` 注解声明，自动建表、自动注册 CRUD API |
| 多态存储 | DbModddel / LocalModddel / RemoteModddel，一套模型对应不同存储后端 |
| PolishNotation 表达式 | 自研条件表达式引擎，替代手写 SQL，天然防注入，支持参数化查询与动态条件拼接 |
| 丰富字段类型 | String / Integer / Long / Double / Currency / Boolean / Time / List / Object 等字段注解 |
| 向量检索 | `@VectorField` 向量字段 + `SIMILAR` 相似度操作符，嵌入模型自动编码与向量距离查询 |
| 关系型字段 | `@Many2One` / `@One2Many` / `@One2One`，声明式关联，查询时自动 JOIN |
| ID 策略 | 雪花算法 / Redis 自增 / DB 号段 / 外部指定，四种策略按需选择 |
| 逻辑删除 | 内置逻辑删除与数据审计 |
| API 文档 | 基于 `@WebInterface` 注解自动生成接口文档，支持 Markdown 导出 |

### 平台治理

| 能力 | 说明 |
|------|------|
| 多租户隔离 | 全局开关 + `@Tenant` 注解，数据行级租户隔离，认证与租户识别分离 |
| 安全体系 | JWT 认证、签名认证、IP 频率限制、登录黑名单、数据规则行级权限过滤 |
| 消息队列 | 内存 MQ（单机）/ Redis MQ（集群）自适应切换 |
| 定时任务 | 声明式 ScheduledJob，支持集群调度 |
| 字典引擎 | 数据字典定义与运行时加载 |
| Excel | 基于 EasyExcel 的导入导出，支持自定义列映射和单元格级控制 |
| MCP 开放 | `McpController` 统一 JSON-RPC 2.0 入口，模型实现 `McpProvider` 即对外暴露工具/资源 |
| 流式与实时 | SSE 流式响应（Flux 返回类型）、WebSocket 双向通信，均为可选依赖 |
| 国际化 | 模型级 `@I18n` 注解，运行时自动翻译 |

### 设计亮点

- **PolishNotation 表达式引擎**：用表达式语法替代原生 SQL，语法树可组合（AND / OR / NOT），同一套表达式可翻译为 SQL WHERE 子句或内存断言，多种存储后端通用。
- **存储层多态抽象**：`Modddel` 基类下分 LocalModddel / DbModddel / RemoteModddel 等实现，Repository 层统一隔离，上层业务代码不感知底层存储差异。
- **可选依赖、按需启用**：可选能力均为 `optional` 依赖，通过 `modddels.xxx.enabled` 配置开关控制，不引入就不报错。纯内存模式（MemoryRepository）无需数据库和 Redis 即可运行。

## 生态与路线图

本仓库由闭源 rofast-boot 开源而来，自 3.0.0 起聚焦模型驱动基座：

| 模块 | 去向 |
|------|------|
| 脚本引擎 / 表单引擎 / 流程引擎 | 已剥离（3.0.0 起不再包含，留在闭源侧） |
| Agent 运行时 / Graph 编排 / LLM 客户端 / 语音 / OCR | 已剥离（3.0.0 起不再包含，迁移至独立仓库 **rofast-harness**） |
| 向量嵌入 / MCP 接口开放 / SSE 流式 / WebSocket | 保留在 modddel（通用数据与接口能力，供 harness 等上层复用） |

## 技术栈

| 组件 | 版本 / 说明 | 是否必选 |
|------|-------------|----------|
| Java | 17+ | 必选 |
| Spring Boot | 3.5.x | 必选 |
| Spring JDBC | spring-boot-starter-jdbc | 当前必选，仅用内存模型时可忽略 |
| Redis | spring-boot-starter-data-redis | 当前必选，仅用内存模型时可忽略 |
| 序列化 | FastJSON 2.0 | 必选 |
| JWT | java-jwt 4.4 | 必选 |
| Excel | EasyExcel 4.0 | 可选 |
| 负载均衡 | Spring Cloud LoadBalancer | 可选 |
| SSE 流式 | reactor-core + spring-webflux | 可选 |
| WebSocket | spring-boot-starter-websocket | 可选 |
| 嵌入模型 | 兼容 OpenAI /v1/embeddings 协议（HTTP 调用，无额外 SDK） | 可选 |

## 快速开始

### 1. 引入依赖

已发布到 Maven Central，直接引入依赖即可：

```xml
<dependency>
    <groupId>io.gitee.heroshenyun</groupId>
    <artifactId>rofast-modddel</artifactId>
    <version>3.0.1</version>
</dependency>
```

### 2. 定义模型

```java
@Data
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
        super.initStructure();
    }
}
```

### 3. 启动注册

```java
@Component
public class ModddelRunner implements ApplicationRunner {

    @Autowired
    private IModddelEnvironment modddelEnvironment;

    @Override
    public void run(ApplicationArguments args) {
        ModddelBootstrap.build()
            .scan("com.yourpackage.modddels")
            .start(modddelEnvironment);
    }
}
```

启动后即可访问 `POST /modddels/project/insert`、`GET /modddels/project/select` 等标准 CRUD 接口，无需编写任何 Controller 或 Service。

## 文档

| 文档 | 说明 |
|------|------|
| [快速开始](doc/quick-start.md) | 从零搭建一个模型驱动应用 |
| [配置说明](doc/config.md) | 全部 `modddels.*` 配置开关 |
| [Excel 指南](doc/excel-guide.md) | 导入导出与列映射 |
| [逻辑删除迁移](doc/logic-delete-migration.md) | 逻辑删除方案与迁移 |
| [表达式引擎](doc/polish.md) | PolishNotation 语法与用法 |
| [WebSocket](doc/websocket.md) | 实时双向通信协议 |

## 适用场景

- 中小型业务系统：快速交付，大幅减少样板代码
- 多租户 SaaS 平台：内置行级租户隔离，开箱即用
- 管理后台 / 中台系统：模型驱动天然适合 CRUD 密集型系统
- 微服务架构：支持 Redis MQ 与集群部署

## 项目状态

- 当前版本：3.0.1（首个开源版本 3.0.0 剥离脚本/流程/表单引擎与 Agent 族后全新起点，已发布至 Maven Central）
- Java 版本：17+
- 开源协议：[Apache-2.0](LICENSE)
- 文档语言：中文
- 托管：Gitee 主仓，GitHub 镜像（镜像地址待补）

## 参与贡献

1. Fork 本仓库
2. 新建 Feat_xxx 分支
3. 提交代码（请附带必要的单元测试）
4. 新建 Pull Request

剥离路线图与待办事项见 [todo.md](todo.md)，欢迎认领。