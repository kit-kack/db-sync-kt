<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# dialect/postgresql

## Purpose
PostgreSQL dialect implementation providing PostgreSQL-specific SQL generation including schema-qualified names, SERIAL types, and PostgreSQL-specific DDL syntax.

## Key Files

| File | Description |
|------|-------------|
| `PostgresqlDialect.kt` | PostgreSQL dialect implementation |
| `PostgresqlDialectRegistrar.kt` | SPI registrar for PostgreSQL dialect |
| `postgresql/PgTableCreateSqlBuilder.kt` | CREATE TABLE SQL builder |
| `postgresql/PgColumnAddSqlBuilder.kt` | ALTER TABLE ADD COLUMN builder |
| `postgresql/PgColumnModifySqlBuilder.kt` | ALTER TABLE ALTER COLUMN builder |
| `postgresql/PgIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `postgresql/PgIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `postgresql/PgTableCommentModifySqlBuilder.kt` | COMMENT ON TABLE builder |
| `postgresql/PgColumnCommentModifySqlBuilder.kt` | COMMENT ON COLUMN builder |
| `postgresql/PgExplicitTypeRemover.kt` | PostgreSQL-specific type cleanup |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/postgresql/` | PostgreSQL-specific SQL builders |
| `src/main/resources/META-INF/services/` | SPI registration |

## For AI Agents

### Working In This Directory
- PostgreSQL uses double quotes for identifier quoting
- Supports schema-qualified table names (schema.table)
- SERIAL/BIGSERIAL for auto-increment columns
- Uses COMMENT ON for table/column comments

### Testing Requirements
- Test against PostgreSQL 12+ or Testcontainers
- Verify schema-qualified name handling

### Common Patterns
- Schema-aware table references
- COMMENT ON syntax vs ALTER TABLE for comments
- Type mapping for SERIAL vs IDENTITY

## Dependencies

### Internal
- `ds-core:base` - Base dialect interfaces

### External
- None specific

<!-- MANUAL: -->
