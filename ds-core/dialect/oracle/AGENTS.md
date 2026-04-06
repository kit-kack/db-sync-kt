<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# dialect/oracle

## Purpose
Oracle dialect implementation providing Oracle-specific SQL generation including sequence-based auto-increment, Oracle data types, and Oracle DDL syntax.

## Key Files

| File | Description |
|------|-------------|
| `OracleDialect.kt` | Oracle dialect implementation |
| `OracleDialectRegistrar.kt` | SPI registrar for Oracle dialect |
| `oracle/OracleTableCreateSqlBuilder.kt` | CREATE TABLE SQL builder |
| `oracle/OracleColumnAddSqlBuilder.kt` | ALTER TABLE ADD builder |
| `oracle/OracleColumnModifySqlBuilder.kt` | ALTER TABLE MODIFY builder |
| `oracle/OracleIndexCreateSqlBuilder.kt` | CREATE INDEX builder |
| `oracle/OracleIndexDropSqlBuilder.kt` | DROP INDEX builder |
| `oracle/OracleTableCommentModifySqlBuilder.kt` | COMMENT ON TABLE builder |
| `oracle/OracleColumnCommentModifySqlBuilder.kt` | COMMENT ON COLUMN builder |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/oracle/` | Oracle-specific SQL builders |
| `src/main/resources/META-INF/services/` | SPI registration |

## For AI Agents

### Working In This Directory
- Oracle uses double quotes for case-sensitive identifiers
- Sequences required for auto-increment (no SERIAL type)
- Limited ALTER TABLE capabilities (no DROP COLUMN in older versions)
- COMMENT ON syntax for metadata

### Testing Requirements
- Requires Oracle database or Docker image for testing
- Consider licensing constraints for CI/CD

### Common Patterns
- Sequence + trigger pattern for auto-increment
- NUMBER(p,s) for numeric types
- VARCHAR2 vs VARCHAR preference

## Dependencies

### Internal
- `ds-core:base` - Base dialect interfaces

### External
- None specific (Oracle JDBC from parent)

<!-- MANUAL: -->
