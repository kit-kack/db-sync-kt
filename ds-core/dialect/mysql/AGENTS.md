<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# dialect/mysql

## Purpose
MySQL dialect implementation providing MySQL-specific SQL generation for DDL (CREATE TABLE, ALTER TABLE, INDEX, FOREIGN KEY) and metadata queries. It implements the `Dialect` contract from `ds-core/base`, extends the base SQL builders, and registers itself through the `DialectRegistrar` SPI.

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/`.

| File | Description |
|------|-------------|
| `MySqlDialect.kt` | `MySqlDialect : Dialect` — MySQL dialect implementation |
| `MySqlDialectRegistrar.kt` | `MySqlDialectRegistrar : DialectRegistrar` — SPI registration entry point |
| `cmd/MySqlQueryTableCmd.kt` | `Cmd` implementation querying table metadata |
| `cmd/MysqlQueryColumnCmd.kt` | `Cmd` implementation querying column metadata |
| `cmd/MysqlQueryIndexCmd.kt` | `Cmd` implementation querying index metadata |
| `cmd/MysqlQueryForeignKeyCmd.kt` | `Cmd` implementation querying foreign key metadata |
| `cmd/MysqlQueryProcedureCmd.kt` / `cmd/MysqlQueryTriggerCmd.kt` | Query stored procedures / triggers (list from information_schema, source from SHOW CREATE) |
| `cmd/MysqlQueryFunctionCmd.kt` / `cmd/MysqlQueryViewCmd.kt` | Query functions / views (same list + SHOW CREATE pattern); MySQL has no sequences |
| `utils/MysqlRoutineDdl.kt` | Function / procedure / view / trigger DDL (DROP IF EXISTS + CREATE, DEFINER stripped, view header rewritten to CREATE VIEW) |
| `cmd/MysqlShowCreate.kt` | `SqlQuery.queryShowCreate` helper: runs SHOW CREATE and extracts the CREATE statement column |
| `sql/MysqlTableCreateSqlBuilder.kt` | CREATE TABLE builder |
| `sql/MysqlTableCommentModifySqlBuilder.kt` | Table comment (`ALTER TABLE ... COMMENT`) builder |
| `sql/MysqlColumnAddSqlBuilder.kt` | ALTER TABLE ADD COLUMN builder |
| `sql/MysqlColumnModifySqlBuilder.kt` | ALTER TABLE MODIFY COLUMN builder |
| `sql/MysqlIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `sql/MysqlIndexModifySqlBuilder.kt` | Index modify builder (old/new index pair) |
| `sql/MysqlIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `sql/MysqlForeignKeyAddSqlBuilder.kt` | ADD CONSTRAINT ... FOREIGN KEY builder |
| `sql/MysqlForeignKeyDropSqlBuilder.kt` | DROP FOREIGN KEY builder |
| `utils/MySqlExplicitInfoRemover.kt` | `object MySqlExplicitInfoRemover` — MySQL-specific explicit type-info cleanup |
| `utils/MySqlUtils.kt` | `object MySqlUtils` — shared MySQL helpers |
| `src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar` | Declares `com.kit.dbsync.core.dialect.mysql.MySqlDialectRegistrar` |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/` | Dialect implementation and SPI registrar (`MySqlDialect.kt`, `MySqlDialectRegistrar.kt`) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/cmd/` | Metadata query commands implementing `Cmd<R>`: table, column, index, foreign key |
| `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/sql/` | MySQL SQL builders extending the `ds-core:base` builder base classes (table, comment, column, index, foreign key) |
| `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/utils/` | MySQL helpers and type-info cleanup (`MySqlUtils.kt`, `MySqlExplicitInfoRemover.kt`) |
| `src/main/resources/META-INF/services/` | SPI registration for `DialectRegistrar` |

## For AI Agents

### Working In This Directory
- Extend the base SQL builders from `ds-core:base` (`SqlBuilder`, `DmlSqlBuilder`); the project dependency is declared as `compileOnly`, so only the compile classpath is provided here
- Register the dialect through the `DialectRegistrar` SPI and the matching `META-INF/services` file — no manual wiring elsewhere
- Put new SQL builders in the `sql/` sub-package and new metadata commands in `cmd/`; classes do not belong in the package root
- Handle MySQL-specific syntax: backtick quoting, `AUTO_INCREMENT`, `MODIFY COLUMN`, `COMMENT`, etc.

### Testing Requirements
- There are no test sources under `ds-core/dialect/mysql/src/test/` (no `src/test` anywhere under `ds-core/`)
- Verify compilation with `./gradlew :ds-core:dialect:ds-sync-mysql:compileKotlin`
- End-to-end verification requires a real MySQL instance; dialect modules are not covered by a mock suite

### Common Patterns
- Extends base interfaces and builder base classes from `ds-core:base`
- Uses backticks for identifier quoting
- Handles MySQL-specific types: INT, VARCHAR, TEXT, etc.
- One builder class per DDL statement kind, constructed from `SqlGenerator` plus the affected model object (`Table`, `TableColumn`, `TableIndex`, `TableForeignKey`)
- Metadata commands implement `Cmd<R>` and are returned by `MySqlDialect`

## Dependencies

### Internal
- `ds-core:base` — declared as `compileOnly(project(":ds-core:ds-sync-base"))` in `ds-core/dialect/mysql/build.gradle.kts`. This is the only project dependency; because it is `compileOnly`, the runtime classpath must supply base (which `ds-core/kernel-starter` does when it pulls in every `:ds-core:dialect:*` project).

### External
- None declared in `ds-core/dialect/mysql/build.gradle.kts` (uses the base module's dependencies)

<!-- MANUAL: -->
