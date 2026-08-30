<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# ds-core

## Purpose
Core library module for database synchronization. Contains the database comparison engine, SQL generation logic, dialect implementations, and configuration handling. This is the heart of the db-sync tool, providing both programmatic API and rule-based configuration support.

## Key Files

| File | Description |
|------|-------------|
| `kernel-starter/src/main/kotlin/com/kit/dbsync/core/DbKits.kt` | Main entry point for programmatic API |
| `base/build.gradle.kts` | Base module dependencies (JDBC, Jackson, Hutool) |
| `kernel-starter/build.gradle.kts` | Kernel module build configuration |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `base/` | Base abstractions: dialect interfaces, models, query utilities, SQL builders (see `base/AGENTS.md`) |
| `kernel-starter/` | Core engine: sync actions, rule engine, SQL generation, storage (see `kernel-starter/AGENTS.md`) |
| `dialect/mysql/` | MySQL dialect implementation (see `dialect/mysql/AGENTS.md`) |
| `dialect/postgresql/` | PostgreSQL dialect implementation (see `dialect/postgresql/AGENTS.md`) |
| `dialect/oracle/` | Oracle dialect implementation (see `dialect/oracle/AGENTS.md`) |
| `dialect/kingbase/` | Kingbase8 dialect implementation (see `dialect/kingbase/AGENTS.md`) |

## For AI Agents

### Working In This Directory
- Follow the modular structure: base for abstractions, kernel for logic, dialects for DB-specific SQL
- When adding new database support, create a new dialect subproject following existing patterns
- Use SPI registration in `META-INF/services/` for dialect auto-discovery

### Testing Requirements
- Run `./gradlew :ds-core:base:test` for base module tests
- Run `./gradlew :ds-core:kernel:test` for kernel module tests
- Add dialect-specific tests in each dialect module

### Common Patterns
- `Dialect` interface with database-specific SQL builders
- `Rule` pattern for configuration-driven filtering and transformation
- Extension functions on `DbKits` for fluent API
- Service Provider Interface (SPI) for dialect registration

## Dependencies

### Internal
- `ds-core:base` - Shared models and interfaces used by all dialects and kernel

### External
- Spring JDBC - Database connectivity
- Jackson - JSON/YAML configuration parsing
- MyBatis-Flex (indirectly via web layer)
- Hutool - Utility library

<!-- MANUAL: -->
