# rofast-modddel

> A metadata-based, model-driven Java backend rapid-development framework — a runtime model engine, not a code generator.

[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)]()
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.x-brightgreen.svg)]()

> This is the English version of [README.md](README.md). The Chinese README is the canonical one; docs under `doc/` are currently Chinese-only.

## Positioning

rofast-modddel is a Java backend framework with the **domain model as its core driving force**. Its goal is to let the framework handle the 80% of repetitive work in business systems (table creation, CRUD APIs, permission checks, internationalization, data auditing, etc.), so developers can focus on the 20% that is real business logic.

You declare models with annotations on Java classes, and the framework automatically registers everything from DDL to HTTP APIs at startup. A single class annotated with `@DomainEntity` is simultaneously:

- A database table definition (DDL auto-generation and structure validation)
- HTTP API endpoints (CRUD auto-registered, no Controller / Service to write)
- A permission control unit (declarative authorization via `@Authorize`, row-level filtering via data rules)
- An internationalization resource (runtime auto-translation via `@I18n`)

## Core Capabilities

### Model Driving & Data Access

| Capability | Description |
|------|------|
| Model-driven | Declared via `@DomainEntity` / `@ValueObject` annotations; tables and CRUD APIs are registered automatically |
| Polymorphic storage | DbModddel / LocalModddel / RemoteModddel — one model mapped to different storage backends |
| PolishNotation expressions | A custom condition-expression engine that replaces hand-written SQL, injection-proof by design, with parameterized queries and dynamic condition composition |
| Rich field types | String / Integer / Long / Double / Currency / Boolean / Time / List / Object field annotations, etc. |
| Vector search | `@VectorField` vector fields + `SIMILAR` similarity operator, with automatic encoding via embedding models and vector-distance queries |
| Relational fields | `@Many2One` / `@One2Many` / `@One2One` — declarative associations with automatic JOINs at query time |
| ID strategies | Snowflake / Redis increment / DB segment / externally assigned — four strategies to choose from |
| Logical deletion | Built-in logical delete and data auditing |
| API docs | Interface documentation auto-generated from `@WebInterface` annotations, with Markdown export |

### Platform Governance

| Capability | Description |
|------|------|
| Multi-tenancy | Global switch + `@Tenant` annotation; row-level tenant isolation, with authentication decoupled from tenant resolution |
| Security | JWT authentication, signature authentication, IP rate limiting, login blacklist, row-level data-rule permission filtering |
| Message queue | In-memory MQ (single node) / Redis MQ (cluster), adapts automatically |
| Scheduled jobs | Declarative ScheduledJob, cluster scheduling supported |
| Dictionary engine | Data dictionary definition and runtime loading |
| Excel | Import/export based on EasyExcel, with custom column mapping and cell-level control |
| MCP exposure | `McpController` as a unified JSON-RPC 2.0 entry; models implementing `McpProvider` expose tools/resources |
| Streaming & realtime | SSE streaming responses (Flux return types) and bidirectional WebSocket, both as optional dependencies |
| i18n | Model-level `@I18n` annotation with runtime auto-translation |

### Design Highlights

- **PolishNotation expression engine**: Replaces raw SQL with an expression syntax whose composable syntax tree (AND / OR / NOT) can be translated into either a SQL WHERE clause or an in-memory assertion, working across multiple storage backends.
- **Polymorphic storage abstraction**: Under the `Modddel` base class sit LocalModddel / DbModddel / RemoteModddel and more; the Repository layer isolates storage uniformly, so upper-layer business code is unaware of storage differences.
- **Optional dependencies, enable on demand**: All optional capabilities are `optional` dependencies controlled by `modddels.xxx.enabled` configuration switches — absent dependencies never cause errors. Pure in-memory mode (MemoryRepository) runs without a database or Redis.

## Ecosystem & Roadmap

This repository was open-sourced from the closed-source rofast-boot. Since 3.0.0 it focuses on the model-driven foundation:

| Module | Destination |
|------|------|
| Script engine / Form engine / Workflow engine | Removed (no longer included since 3.0.0, kept on the closed-source side) |
| Agent runtime / Graph orchestration / LLM client / Speech / OCR | Removed (no longer included since 3.0.0, migrated to the separate repository **rofast-harness**) |
| Vector embedding / MCP exposure / SSE streaming / WebSocket | Kept in modddel (general data & interface capabilities reused by harness and other upper layers) |

## Tech Stack

| Component | Version / Description | Required |
|------|-------------|----------|
| Java | 17+ | Required |
| Spring Boot | 3.5.x | Required |
| Spring JDBC | spring-boot-starter-jdbc | Currently required; can be ignored when using in-memory models only |
| Redis | spring-boot-starter-data-redis | Currently required; can be ignored when using in-memory models only |
| Serialization | FastJSON 2.0 | Required |
| JWT | java-jwt 4.4 | Required |
| Excel | EasyExcel 4.0 | Optional |
| Load balancing | Spring Cloud LoadBalancer | Optional |
| SSE streaming | reactor-core + spring-webflux | Optional |
| WebSocket | spring-boot-starter-websocket | Optional |
| Embedding model | OpenAI /v1/embeddings protocol compatible (plain HTTP calls, no extra SDK) | Optional |

## Quick Start

### 1. Add the dependency

Available on Maven Central — just add the dependency:

```xml
<dependency>
    <groupId>io.gitee.heroshenyun</groupId>
    <artifactId>rofast-modddel</artifactId>
    <version>3.0.1</version>
</dependency>
```

### 2. Define a model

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

### 3. Start and register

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

After startup, standard CRUD endpoints such as `POST /modddels/project/insert` and `GET /modddels/project/select` are immediately available — no Controller or Service required.

## Documentation

| Document | Description |
|------|------|
| [Quick Start](doc/quick-start.md) | Building a model-driven app from scratch (Chinese) |
| [Configuration](doc/config.md) | All `modddels.*` configuration switches (Chinese) |
| [Excel Guide](doc/excel-guide.md) | Import/export and column mapping (Chinese) |
| [Logical Delete Migration](doc/logic-delete-migration.md) | Logical delete scheme and migration (Chinese) |
| [Expression Engine](doc/polish.md) | PolishNotation syntax and usage (Chinese) |
| [WebSocket](doc/websocket.md) | Bidirectional realtime protocol (Chinese) |

## Use Cases

- Small and mid-size business systems: rapid delivery with far less boilerplate
- Multi-tenant SaaS platforms: built-in row-level tenant isolation, ready to use
- Admin backends / middle-platform systems: model-driven design naturally fits CRUD-heavy systems
- Microservice architectures: Redis MQ and cluster deployment supported

## Project Status

- Current version: 3.0.1 (the first open-source line started with 3.0.0, a fresh start after removing the script/workflow/form engines and the agent family; now published on Maven Central)
- Java version: 17+
- License: [Apache-2.0](LICENSE)
- Documentation language: Chinese (this README is the English overview)
- Hosting: Gitee as the primary repository, with a GitHub mirror (mirror URL to be added)

## Contributing

1. Fork this repository
2. Create a Feat_xxx branch
3. Commit your code (please include the necessary unit tests)
4. Open a Pull Request

For the removal roadmap and pending items, see [todo.md](todo.md) — contributions welcome.
