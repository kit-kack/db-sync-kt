<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# base

## Purpose
Base module containing shared abstractions, interfaces, and utilities used across the db-sync core library. Defines the contract for database dialects, data models, query utilities, and the default SQL building blocks that dialect modules extend. It is the lowest-level module of `ds-core` and declares no internal project dependencies.

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/core/`.

| File | Description |
|------|-------------|
| `dialect/Dialect.kt` | `Dialect` interface: database-specific SQL builders, identifier quoting, metadata commands |
| `dialect/DialectRegistrar.kt` | `DialectRegistrar` SPI interface implemented by every dialect module |
| `dialect/DialectRegistry.kt` | SPI-based dialect registration and lookup |
| `dialect/DialectConstants.kt` | Shared dialect constants |
| `dialect/common/InsertSqlBuilder.kt` | Default INSERT builder |
| `dialect/common/UpdateSqlBuilder.kt` | Default UPDATE builder |
| `dialect/common/DeleteSqlBuilder.kt` | Default DELETE builder |
| `dialect/common/TruncateSqlBuilder.kt` | Default TRUNCATE builder |
| `dialect/common/ColumnDropSqlBuilder.kt` | Default DROP COLUMN builder |
| `model/TableModel.kt` | Table models: `Table`, `LiteTable`, `TableColumn`, `TableIndex`, `TableColumnType` |
| `model/Row.kt` | `Row` abstraction with `LiteRow` / `TableRow` implementations |
| `model/RowMappers.kt` | JDBC row mappers (`LowercaseColumnMapRowMapper`) |
| `model/TableForeignKey.kt` | Foreign key model |
| `model/DbProcedure.kt` | Stored-procedure model (`name` / `source` / `comment`) |
| `model/TableTrigger.kt` | Trigger model (`tableName` / `triggerName` / `triggerEvent` / `source`) |
| `model/DbFunction.kt` / `model/DbView.kt` / `model/DbSequence.kt` | Schema-level object models (`name` / `source` / `comment`), each with `diffWith` returning change reasons |
| `model/NormalizeDefinition.kt` | `normalizeDefinition` (whitespace-folding compare) and `stripDefinerClause` (MySQL DEFINER removal) |
| `model/IndexType.kt` | Index type model |
| `model/type/QuoteStr.kt` | Identifier quoting character holder |
| `model/type/TypeMappingHelper.kt` | Column type mapping resolution driven by `resources/type-mapping/` |
| `query/Cmd.kt` | `Cmd<R>` interface implemented by per-dialect metadata commands |
| `query/MetadataQuery.kt` | Cross-dialect metadata querying (`TableNameSpace`) |
| `query/SqlQuery.kt` | SQL execution helper over `NamedParameterJdbcTemplate` |
| `result/SqlGenerator.kt` | SQL generation orchestration |
| `result/SqlResult.kt` | `SqlType`, `SqlResult` and `StatementType` output model |
| `result/SqlContentType.kt` | SQL content type enum |
| `result/SqlOutputStyle.kt` | SQL output style enum |
| `result/builder/SqlBuilder.kt` | Abstract base class for every SQL builder |
| `result/builder/DmlSqlBuilder.kt` | Abstract base for DML builders, plus the `Position` enum |
| `result/builder/DropObjectSqlBuilder.kt` / `CreateOrReplaceSqlBuilder.kt` | Raw DDL builders for schema objects (DROP OBJECT / definition text as-is); SqlType 540-584 keys for trigger/view/procedure/function/sequence |
| `result/support/GenContext.kt` | `GenContext` / `GenParams` passed to builders during generation |
| `result/support/Groupify.kt` | Row grouping support (`GroupifyItem`) |
| `result/support/OriginSql.kt` | Original SQL wrapper |
| `utils/Holder.kt` | `LookupKey`, `AttrHolder` and `EnvHolder` holders |
| `utils/Option.kt` | `Option` sealed type for functional optional handling |
| `utils/SqlOperation.kt` | SQL operation construction (`SqlOperation`, `Operation`, `SqlContext`) |
| `utils/ClassScanHelper.kt` | Classpath scanning helper and the `@Search` annotation |
| `utils/Misc.kt` | Top-level helpers (`asTrue`, `ifNotEmpty`, `requireNotBlank`, `parseYamlToMap`) |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/config/` | Configuration enums: `Env.kt`, `IdentifierStoreMode.kt` |
| `src/main/kotlin/com/kit/dbsync/core/dialect/` | Dialect contract and SPI registry (`Dialect.kt`, `DialectRegistrar.kt`, `DialectRegistry.kt`, `DialectConstants.kt`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/common/` | Common SQL builders (Insert, Update, Delete, Truncate, ColumnDrop) |
| `src/main/kotlin/com/kit/dbsync/core/model/` | Data models: `TableModel.kt`, `Row.kt`, `RowMappers.kt`, `TableForeignKey.kt`, `IndexType.kt` |
| `src/main/kotlin/com/kit/dbsync/core/model/type/` | Type quoting and mapping: `QuoteStr.kt`, `TypeMappingHelper.kt` |
| `src/main/kotlin/com/kit/dbsync/core/query/` | Query utilities: `Cmd.kt`, `MetadataQuery.kt`, `SqlQuery.kt` |
| `src/main/kotlin/com/kit/dbsync/core/result/` | Result handling and SQL generation: `SqlGenerator.kt`, `SqlResult.kt`, `SqlContentType.kt`, `SqlOutputStyle.kt` |
| `src/main/kotlin/com/kit/dbsync/core/result/builder/` | Builder base classes: `SqlBuilder.kt`, `DmlSqlBuilder.kt` |
| `src/main/kotlin/com/kit/dbsync/core/result/support/` | Generation support: `GenContext.kt`, `Groupify.kt`, `OriginSql.kt` |
| `src/main/kotlin/com/kit/dbsync/core/utils/` | Utilities: `AlignRow.kt`, `ClassScanHelper.kt`, `EmbedSpelPayload.kt`, `Holder.kt`, `Misc.kt`, `Option.kt`, `SqlOperation.kt` |
| `src/main/resources/type-mapping/` | 4x4 dialect type-mapping matrix: `{mysql,postgresql,oracle,kingbase}/{mysql,postgresql,oracle,kingbase}.yml` |

## For AI Agents

### Working In This Directory
- This module holds the shared abstractions **plus** the default SQL builders; dialect-specific SQL must stay in the `ds-core/dialect/*` modules
- The programmatic entry point is **not** here: `DbKits` lives in `ds-core/kernel-starter/src/main/kotlin/com/kit/dbsync/core/DbKits.kt`
- Keep `Dialect`, `Cmd`, `SqlBuilder` and the model classes stable — `kernel-starter` and all four dialects compile against them
- `settings.gradle.kts` renames the leaf Gradle project to `ds-sync-base`, so the module is referenced as `project(":ds-core:ds-sync-base")` while its directory is `ds-core/base`

### Testing Requirements
- There are currently no test sources under `ds-core/base/src/test/` (only `kernel-starter` has `src/test/kotlin`)
- Verify compilation with `./gradlew :ds-core:ds-sync-base:compileKotlin`
- Repo-wide `./gradlew build` / `test` is not runnable without live databases — use `-x test` or just `compileKotlin` when no database is available

### Common Patterns
- Interface-based design for extensibility
- `Holder<T>` / `AttrHolder` pattern for scoped attribute storage
- `Option<T>` for functional optional handling
- Extension functions for fluent APIs
- Service Provider Interface (SPI) for dialect discovery (`DialectRegistrar` + `META-INF/services`)
- `Cmd<R>` implementations encapsulate per-dialect metadata SQL

## Dependencies

### Internal
- None — `ds-core/base` is the root abstraction module. `ds-core/kernel-starter` and every `ds-core/dialect/*` module depend on it, never the reverse.

### External
Declared in `ds-core/base/build.gradle.kts`, all as `api`:
- Spring JDBC (`spring-boot-starter-jdbc`, version from `kit.versions.spring.boot`) - For DataSource and JDBC types
- Jackson (`jackson-module-kotlin`) - For JSON/YAML configuration
- Kotlin Reflect - For type introspection
- Hutool (`cn.hutool:hutool-core`) - Utility library
- Apache Commons Lang3 - String/collection helpers
- Druid (`com.alibaba:druid`) - Connection pooling
- `kit.kitool.common`, `kit.kitool.console`, `kit.kotlin.logging` - Version-catalog (`kit`) libraries

<!-- MANUAL: -->
