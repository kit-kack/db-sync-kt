<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# dialect/postgresql

## Purpose
PostgreSQL dialect implementation providing PostgreSQL-specific SQL generation including schema-qualified names, SERIAL types, and PostgreSQL-specific DDL syntax.
Gradle project path: `:ds-core:dialect:ds-sync-postgresql` (leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).
`PostgresqlDialect` is declared `open` and is the superclass of the Kingbase dialect.

## Key Files

| File | Description |
|------|-------------|
| `PostgresqlDialect.kt` | PostgreSQL dialect implementation (`open class PostgresqlDialect : Dialect`) |
| `PostgresqlDialectRegistrar.kt` | SPI registrar for PostgreSQL dialect |
| `cmd/PgQueryTableCmd.kt` | Query tables and their comments |
| `cmd/PgQueryColumnCmd.kt` | Query table columns |
| `cmd/PgQueryIndexCmd.kt` | Query indexes |
| `cmd/PgQueryForeignKeyCmd.kt` | Query foreign keys |
| `cmd/PgQueryProcedureCmd.kt` / `cmd/PgQueryTriggerCmd.kt` | Query stored procedures (prokind, PG 11+) / triggers (pg_get_triggerdef) |
| `cmd/PgQueryFunctionCmd.kt` / `cmd/PgQueryViewCmd.kt` / `cmd/PgQuerySequenceCmd.kt` | Query functions (prokind / proisagg fallback), views (pg_get_viewdef), sequences (pg_sequences, excludes owned sequences) |
| `utils/PgRoutineDdl.kt` | Function / procedure (CREATE OR REPLACE, DROP+CREATE when RETURNS type changes), view (OR REPLACE), trigger (DROP TRIGGER ON table + CREATE), sequence (CREATE / ALTER / DROP) |
| `sql/PgTableCreateSqlBuilder.kt` | CREATE TABLE SQL builder |
| `sql/PgColumnAddSqlBuilder.kt` | ALTER TABLE ADD COLUMN builder |
| `sql/PgColumnModifySqlBuilder.kt` | ALTER TABLE ALTER COLUMN builder |
| `sql/PgColumnDefaultModifySqlBuilder.kt` | ALTER COLUMN default change builder (called from `PgColumnModifySqlBuilder`) |
| `sql/PgColumnCommentModifySqlBuilder.kt` | COMMENT ON COLUMN builder |
| `sql/PgTableCommentModifySqlBuilder.kt` | COMMENT ON TABLE builder |
| `sql/PgIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `sql/PgIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `sql/PgForeignKeyAddSqlBuilder.kt` | ADD CONSTRAINT FOREIGN KEY builder |
| `sql/PgForeignKeyDropSqlBuilder.kt` | DROP CONSTRAINT FOREIGN KEY builder |
| `utils/PgUtils.kt` | Shared helpers (not-null marking, default-value bracketing) |
| `utils/PgExplicitTypeRemover.kt` | Removes explicit type casts from PostgreSQL expressions; used by the `cmd/` query commands |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/postgresql/` | Dialect entry point: `PostgresqlDialect`, `PostgresqlDialectRegistrar` |
| `src/main/kotlin/com/kit/dbsync/core/dialect/postgresql/cmd/` | Metadata query commands (`PgQueryTableCmd`, `PgQueryColumnCmd`, `PgQueryIndexCmd`, `PgQueryForeignKeyCmd`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/postgresql/sql/` | SQL builders (`Pg*SqlBuilder`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/postgresql/utils/` | Helpers: `PgUtils`, `PgExplicitTypeRemover` |
| `src/main/resources/META-INF/services/` | SPI registration (`com.kit.dbsync.core.dialect.DialectRegistrar`) |

## For AI Agents

### Working In This Directory
- PostgreSQL uses double quotes for identifier quoting
- Supports schema-qualified table names (schema.table)
- SERIAL/BIGSERIAL for auto-increment columns
- Uses COMMENT ON for table/column comments
- `SqlType.MODIFY_INDEX` and `SqlType.MODIFY_FOREIGN_KEY` are emitted as a drop (`prefixBuilder`) followed by a create
- Registered via SPI: `src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar` contains `com.kit.dbsync.core.dialect.postgresql.PostgresqlDialectRegistrar`
- Type-mapping YAML lives in `ds-core/base/src/main/resources/type-mapping/`, not in this module

### Testing Requirements
- This module has no `src/test` source set; `ds-core/**` ships no unit-test suite
- Verify compilation with `./gradlew :ds-core:dialect:ds-sync-postgresql:compileKotlin`
- Changes here also affect Kingbase, which subclasses `PostgresqlDialect`
- If database-backed tests are added, target PostgreSQL 12+ or Testcontainers

### Common Patterns
- Schema-aware table references
- COMMENT ON syntax vs ALTER TABLE for comments
- Type mapping for SERIAL vs IDENTITY
- `prefixBuilder` on a builder to prepend a conflicting DROP before the generated statement

## Dependencies

### Internal
- `:ds-core:ds-sync-base` (compileOnly) - Base dialect interfaces, models and SQL generation support

### External
- None declared directly; `com.alibaba.druid.DbType` is provided transitively by `ds-sync-base`

<!-- MANUAL: -->
