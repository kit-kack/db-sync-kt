<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# base

## Purpose
Base module containing shared abstractions, interfaces, and utilities used across the db-sync core library. Defines the contract for database dialects, data models, query utilities, and SQL building blocks.

## Key Files

| File | Description |
|------|-------------|
| `Dialect.kt` | Core dialect interface defining database-specific behavior |
| `DialectRegistry.kt` | SPI-based dialect registration and lookup |
| `TableModel.kt` | Data model representing database table structure |
| `Row.kt` / `RowMappers.kt` | Row data abstraction and JDBC mappers |
| `SqlQuery.kt` | SQL query utilities |
| `SqlResult.kt` | SQL result/output abstraction |
| `DbKits.kt` | Main entry point in kernel module (uses base types) |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/config/` | Configuration loading (Env.kt) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/` | Dialect interfaces and registry |
| `src/main/kotlin/com/kit/dbsync/core/dialect/common/` | Common SQL builders (Insert, Update, Delete, Truncate) |
| `src/main/kotlin/com/kit/dbsync/core/model/` | Data models: TableModel, Row, IndexType |
| `src/main/kotlin/com/kit/dbsync/core/model/type/` | Type system: DynamicType, TypeMappingHelper |
| `src/main/kotlin/com/kit/dbsync/core/query/` | Query utilities: MetadataQuery, SqlQuery |
| `src/main/kotlin/com/kit/dbsync/core/result/` | Result handling and SQL generation |
| `src/main/kotlin/com/kit/dbsync/core/utils/` | Utilities: Holder, Option, ClassScanHelper |
| `src/main/resources/type-mapping/` | Type mapping configs per database |

## For AI Agents

### Working In This Directory
- This module contains **abstractions only** - no implementation logic
- Dialect implementations are in separate `dialect/` submodules
- Keep interfaces stable as they are consumed by kernel and dialects

### Testing Requirements
- Unit tests for utilities and mappers
- Tests should not require database connections

### Common Patterns
- Interface-based design for extensibility
- `Holder<T>` pattern for thread-local storage
- `Option<T>` for functional optional handling
- Extension functions for fluent APIs
- Service Provider Interface (SPI) for dialect discovery

## Dependencies

### External
- Spring JDBC - For DataSource and JDBC types
- Jackson - For JSON/YAML configuration
- Kotlin Reflect - For type introspection
- Hutool - Utility library

<!-- MANUAL: -->
