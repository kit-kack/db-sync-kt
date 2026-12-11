<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# dialect/oracle

## Purpose
Oracle dialect implementation providing Oracle-specific SQL generation: double-quoted identifiers, Oracle data types, `COMMENT ON` metadata, and Oracle literal escaping (`hextoraw`, `to_date`, `to_timestamp`, `chr`).
Gradle project path: `:ds-core:dialect:ds-sync-oracle` (leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).
Auto-increment is **not** generated: whenever a column is marked auto-increment the builders append an SQL comment telling the reader to implement identity or a sequence manually.

## Key Files

| File | Description |
|------|-------------|
| `OracleDialect.kt` | Oracle dialect implementation (`class OracleDialect : Dialect`) |
| `OracleDialectRegistrar.kt` | SPI registrar for Oracle dialect |
| `cmd/OracleQueryTableCmd.kt` | Query tables and their comments |
| `cmd/OracleQueryColumnCmd.kt` | Query table columns |
| `cmd/OracleQueryIndexCmd.kt` | Query indexes |
| `cmd/OracleQueryForeignKeyCmd.kt` | Query foreign keys |
| `cmd/OracleQueryProcedureCmd.kt` / `cmd/OracleQueryTriggerCmd.kt` | Query standalone procedures / triggers (source aggregated from USER_SOURCE) |
| `cmd/OracleSourceAggregate.kt` | `SqlQuery.queryUserSource` helper: joins USER_SOURCE lines per object |
| `cmd/OracleQueryFunctionCmd.kt` / `cmd/OracleQueryViewCmd.kt` / `cmd/OracleQuerySequenceCmd.kt` | Query functions / views (USER_SOURCE) and sequences (USER_SEQUENCES rebuilt, excludes ISEQ$$ identity sequences) |
| `utils/OracleRoutineDdl.kt` | Function / procedure / view / trigger (CREATE OR REPLACE enforced from USER_SOURCE text), sequence (CREATE / ALTER / DROP) |
| `sql/OracleTableCreateSqlBuilder.kt` | CREATE TABLE SQL builder |
| `sql/OracleColumnAddSqlBuilder.kt` | ALTER TABLE ADD builder |
| `sql/OracleColumnModifySqlBuilder.kt` | ALTER TABLE MODIFY builder |
| `sql/OracleColumnCommentModifySqlBuilder.kt` | COMMENT ON COLUMN builder |
| `sql/OracleTableCommentModifySqlBuilder.kt` | COMMENT ON TABLE builder |
| `sql/OracleIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `sql/OracleIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `sql/OracleForeignKeyAddSqlBuilder.kt` | ADD CONSTRAINT FOREIGN KEY builder |
| `sql/OracleForeignKeyDropSqlBuilder.kt` | DROP CONSTRAINT FOREIGN KEY builder |
| `utils/OracleUtils.kt` | Shared helpers: default-value bracketing and SQL content type resolution |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/oracle/` | Dialect entry point: `OracleDialect`, `OracleDialectRegistrar` |
| `src/main/kotlin/com/kit/dbsync/core/dialect/oracle/cmd/` | Metadata query commands (`OracleQueryTableCmd`, `OracleQueryColumnCmd`, `OracleQueryIndexCmd`, `OracleQueryForeignKeyCmd`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/oracle/sql/` | SQL builders (`Oracle*SqlBuilder`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/oracle/utils/` | Helpers: `OracleUtils` |
| `src/main/resources/META-INF/services/` | SPI registration (`com.kit.dbsync.core.dialect.DialectRegistrar`) |

## For AI Agents

### Working In This Directory
- Oracle uses double quotes for case-sensitive identifiers
- Auto-increment is not emitted; builders only append a `-- auto_increment(you need implement identity or sequence )` comment
- COMMENT ON syntax for metadata
- String literals with newlines/tabs are rewritten with `chr(9|10|13)` concatenation; dates use `to_date` / `to_timestamp`
- `SqlType.MODIFY_INDEX` and `SqlType.MODIFY_FOREIGN_KEY` are emitted as a drop (`prefixBuilder`) followed by a create
- Registered via SPI: `src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar` contains `com.kit.dbsync.core.dialect.oracle.OracleDialectRegistrar`
- Type-mapping YAML lives in `ds-core/base/src/main/resources/type-mapping/`, not in this module

### Testing Requirements
- This module has no `src/test` source set; `ds-core/**` ships no unit-test suite
- Verify compilation with `./gradlew :ds-core:dialect:ds-sync-oracle:compileKotlin`
- Database-backed testing requires an Oracle instance or Docker image; consider licensing constraints for CI/CD

### Common Patterns
- `NUMBER(p,s)` for numeric types
- `VARCHAR2` vs `VARCHAR` preference
- `COMMENT ON` syntax for table/column comments
- `prefixBuilder` on a builder to prepend a conflicting DROP before the generated statement
- `OracleUtils.addBracketIfNeed(...)` when emitting default values

## Dependencies

### Internal
- `:ds-core:ds-sync-base` (compileOnly) - Base dialect interfaces, models and SQL generation support

### External
- None declared directly; Oracle JDBC driver and `com.alibaba.druid.DbType` are provided by the consuming application / `ds-sync-base`

<!-- MANUAL: -->
