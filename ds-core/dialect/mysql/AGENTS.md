<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# dialect/mysql

## Purpose
MySQL dialect implementation providing MySQL-specific SQL generation for DDL (CREATE TABLE, ALTER TABLE, INDEX) and DML operations.

## Key Files

| File | Description |
|------|-------------|
| `MySqlDialect.kt` | MySQL dialect implementation |
| `MySqlDialectRegistrar.kt` | SPI registrar for MySQL dialect |
| `mysql/MysqlTableCreateSqlBuilder.kt` | CREATE TABLE SQL builder |
| `mysql/MysqlColumnAddSqlBuilder.kt` | ALTER TABLE ADD COLUMN builder |
| `mysql/MysqlColumnModifySqlBuilder.kt` | ALTER TABLE MODIFY COLUMN builder |
| `mysql/MysqlIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `mysql/MysqlIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `mysql/MysqlTableCommentModifySqlBuilder.kt` | Table comment builder |
| `mysql/MySqlExplicitInfoRemover.kt` | MySQL-specific type cleanup |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/mysql/` | MySQL-specific SQL builders |
| `src/main/resources/META-INF/services/` | SPI registration |

## For AI Agents

### Working In This Directory
- Extend base SQL builders from `ds-core:base`
- Register dialect via `DialectRegistrar` SPI
- Handle MySQL-specific syntax: backtick quoting, AUTO_INCREMENT, etc.

### Testing Requirements
- Test against real MySQL instance or Testcontainers
- Verify generated SQL with MySQL syntax validator

### Common Patterns
- Extends base interfaces from `ds-core:base`
- Uses backticks for identifier quoting
- Handles MySQL-specific types: INT, VARCHAR, TEXT, etc.

## Dependencies

### Internal
- `ds-core:base` - Base dialect interfaces and SQL builders

### External
- None specific (uses base dependencies)

<!-- MANUAL: -->
