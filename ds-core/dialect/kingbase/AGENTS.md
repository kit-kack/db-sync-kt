<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# dialect/kingbase

## Purpose
Kingbase8 (人大金仓) database dialect. Kingbase is PostgreSQL-compatible, so this module is deliberately minimal: `KingbaseDialect` extends `PostgresqlDialect` from `ds-core:dialect:postgresql` and only overrides the Druid `dbType`. All SQL builders, query commands and type handling are inherited unchanged — this module defines no builders and no type-mapping resources of its own.
Gradle project path: `:ds-core:dialect:ds-sync-kingbase` (leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).

## Key Files

| File | Description |
|------|-------------|
| `KingbaseDialect.kt` | `class KingbaseDialect : PostgresqlDialect()`; the only override is `dbType = DbType.kingbase` (11 lines total) |
| `KingbaseDialectRegistrar.kt` | SPI registrar; registers `DialectConstants.KINGBASE` in the `DialectRegistry` |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/` | The two Kotlin files of this module, in the shared root dialect package `com.kit.dbsync.core.dialect` (no `kingbase` sub-package exists) |
| `src/main/resources/META-INF/services/` | SPI registration: `com.kit.dbsync.core.dialect.DialectRegistrar` contains `com.kit.dbsync.core.dialect.KingbaseDialectRegistrar` |

## For AI Agents

### Working In This Directory
- Keep this module tiny: Kingbase reuses the entire PostgreSQL implementation by inheritance, so dialect behavior changes belong in `ds-core:dialect:postgresql` (they then automatically apply to Kingbase)
- The only Kingbase-specific decision here is the Druid `dbType` (`com.alibaba.druid.DbType.kingbase`), which drives keyword quoting, literal escaping and type mapping selection
- Kingbase type mappings are **not** in this module; they live in `ds-core/base/src/main/resources/type-mapping/kingbase/` (`kingbase.yml`, `mysql.yml`, `oracle.yml`, `postgresql.yml`)
- Registration is SPI-only: `src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar`; `ds-core/kernel-starter/build.gradle.kts` picks up every dialect directory automatically
- Because `PostgresqlDialect` is `open`, overriding a builder or query command means overriding the corresponding method here rather than copying PostgreSQL code

### Testing Requirements
- This module has no `src/test` source set; `ds-core/**` ships no unit-test suite
- Verify compilation with `./gradlew :ds-core:dialect:ds-sync-kingbase:compileKotlin`
- Both dependencies of this module must exist for it to compile, so a PostgreSQL-side rename breaks Kingbase first
- Accurate runtime testing requires a Kingbase8 database; verify compatibility mode if available via `application-local.yml`

### Common Patterns
- Inheritance over duplication: `KingbaseDialect : PostgresqlDialect()` plus a `dbType` override
- New behavior is added by making `PostgresqlDialect` extensible (e.g. `open` members) and overriding it here
- Type mapping is configuration-driven per (source, target) pair under `ds-core/base/src/main/resources/type-mapping/`

## Dependencies

### Internal
- `:ds-core:ds-sync-base` - Base dialect interfaces and models (declared `compileOnly`, provided by the consuming application)
- `:ds-core:dialect:ds-sync-postgresql` - `PostgresqlDialect` superclass and all inherited SQL generation (declared as a regular `implementation` dependency, so it is packaged with Kingbase)

### External
- Kingbase JDBC driver (supplied by the consuming application, e.g. `ds-test`; not declared in this module)

<!-- MANUAL: -->
