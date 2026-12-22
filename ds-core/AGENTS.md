<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# ds-core

## Purpose
Core library module for database synchronization. Contains the database comparison engine, SQL generation logic, dialect implementations, and configuration handling. This is the heart of the db-sync tool, providing both programmatic API and rule-based configuration support.

Built as a set of publishable artifacts under group `io.github.kit-kack` (artifact `db-sync-<directory>`): every `:ds-core:*` module gets `java-library` + `signing` + `com.vanniktech.maven.publish` applied from the root build script.

## Key Files

| File | Description |
|------|-------------|
| `kernel-starter/src/main/kotlin/com/kit/dbsync/core/DbKits.kt` | Main entry point for the programmatic API (`DbKits.execute`) |
| `kernel-api/src/main/kotlin/com/kit/dbsync/core/action/AdvancedAction.kt` | Public action interface: sync / override / channel methods |
| `kernel-api/src/main/kotlin/com/kit/dbsync/core/action/SqlChannel.kt` | SQL collection channel (replaced the former `Chain` API) |
| `kernel-api/src/main/kotlin/com/kit/dbsync/core/config/SqlTemplate.kt` | Query and table-metadata facade passed into the `DbKits.execute` block |
| `base/src/main/kotlin/com/kit/dbsync/core/dialect/Dialect.kt` | Dialect SPI interface |
| `base/build.gradle.kts` | Base module dependencies (JDBC, Jackson, Hutool) |
| `kernel-starter/build.gradle.kts` | Engine module build: depends on kernel-api plus **all** dialect projects |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `base/` | Base abstractions: dialect interfaces, models, query/metadata utilities, SQL builders, `resources/type-mapping/` (see `base/AGENTS.md`) |
| `kernel-api/` | Interfaces and models only: `AdvancedAction`, `SqlChannel`, rule framework and implementations, config properties, `DataLoader`, `ext/usetable` (see `kernel-api/AGENTS.md`) |
| `kernel-starter/` | Engine implementation: `DbKits`, `ConfigFlyweightImpl`, sync pipeline, SQL storage, event dispatch (see `kernel-starter/AGENTS.md`) |
| `ext-script/` | Kotlin script extension: `executeKotlinScript`, `ScriptContext`, `ScriptInterceptor` (see `ext-script/AGENTS.md`) |
| `dialect/mysql/` | MySQL dialect implementation (see `dialect/mysql/AGENTS.md`) |
| `dialect/postgresql/` | PostgreSQL dialect implementation (see `dialect/postgresql/AGENTS.md`) |
| `dialect/oracle/` | Oracle dialect implementation (see `dialect/oracle/AGENTS.md`) |
| `dialect/kingbase/` | Kingbase8 dialect: extends `PostgresqlDialect`, only overrides Druid `dbType` (see `dialect/kingbase/AGENTS.md`) |
| `sql/` | Generated SQL output directory (runtime artifact — do not hand-edit) |

The former single `kernel/` module was split into `kernel-api` + `kernel-starter`; **there is no `:ds-core:kernel` Gradle project anymore**.

## For AI Agents

### Working In This Directory
- Follow the modular structure: `base` for abstractions, `kernel-api` for interfaces/models, `kernel-starter` for logic, `dialect/*` for DB-specific SQL.
- **Put new interfaces in `kernel-api`, not `kernel-starter`** — `kernel-api` must stay free of engine implementation; `kernel-starter` is what wires in dialects and Spring runtime pieces.
- When adding new database support, create a new dialect subproject following existing patterns.
- Use SPI registration in `META-INF/services/` for dialect auto-discovery.
- Gradle project paths carry a `ds-sync-` prefix (`:ds-core:ds-sync-kernel-api`), unlike the directory names.

### Testing Requirements
- `kernel-starter` has pure-logic unit tests under `src/test/kotlin` (run `./gradlew :ds-core:ds-sync-kernel-starter:test`), and `dialect/oracle` has a unit test; the rest of `ds-core/**` has no test sources.
- Verify changes compile with `./gradlew :ds-core:ds-sync-kernel-api:compileKotlin` and `./gradlew :ds-core:ds-sync-kernel-starter:compileKotlin`.
- Integration verification needs real databases and is done in `ds-test` with a `sync-*.yml` profile.

### Common Patterns
- `Dialect` interface with database-specific SQL builders
- `Rule` pattern for configuration-driven filtering and transformation
- Extension functions on `SqlTemplate` for the fluent storage API (`useFileSqlStorage`, `useSqlStorage`, ...)
- Service Provider Interface (SPI) for dialect registration
- `DataLoader` abstraction over row sources (lazy cursor vs in-memory collection)

## Dependencies

### Internal
- `ds-core:base` (`:ds-core:ds-sync-base`) - Shared models and interfaces used by all dialects and the kernel
- `ds-core:kernel-api` (`:ds-core:ds-sync-kernel-api`) - consumed by `kernel-starter`
- all `:ds-core:dialect:*` - pulled in dynamically by `kernel-starter`

### External
- Spring JDBC - Database connectivity
- Jackson - JSON/YAML configuration parsing
- MyBatis-Flex (indirectly via web layer)
- Hutool - Utility library
- Druid SQL parser - SQL AST parsing/paging (`PagerUtils`, `SQLUtils`)

<!-- MANUAL: -->

## 补充说明（人工维护）

- **构建校验命令**（Windows 用 `gradlew.bat`）：
  ```bash
  ./gradlew :ds-core:ds-sync-kernel-api:compileKotlin
  ./gradlew :ds-core:ds-sync-kernel-starter:compileKotlin
  ```
- `kernel-api` 没有测试目录；`kernel-starter` 有纯逻辑单元测试（`ds-core/kernel-starter/src/test`）；集成测试在 `ds-test` 中运行，需要真实数据库连接。
- 面向使用者的文档在 `ds-web-app/docs/`（VitePress）：`guide/` 是 YAML 配置手册，`code/` 是编程 API 手册。改动公开 API（`AdvancedAction`、`SqlChannel`、`DataLoader`、存储扩展函数、规则参数）时同步更新对应页面。
