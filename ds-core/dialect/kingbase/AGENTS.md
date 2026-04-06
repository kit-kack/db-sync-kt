<!-- Parent: ../../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# dialect/kingbase

## Purpose
Kingbase8 (人大金仓) database dialect implementation. Kingbase is a Chinese PostgreSQL-compatible database, so this dialect extends PostgreSQL patterns with Kingbase-specific adaptations.

## Key Files

| File | Description |
|------|-------------|
| `KingbaseDialect.kt` | Kingbase dialect implementation |
| `KingbaseDialectRegistrar.kt` | SPI registrar for Kingbase dialect |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/dialect/` | Kingbase dialect classes |
| `src/main/resources/META-INF/services/` | SPI registration |

## For AI Agents

### Working In This Directory
- Kingbase8 is PostgreSQL-compatible with some differences
- May reuse PostgreSQL builders where syntax matches
- Handle Kingbase-specific types and keywords

### Testing Requirements
- Requires Kingbase8 database for accurate testing
- Test compatibility mode if available

### Common Patterns
- Inherits from or delegates to PostgreSQL dialect
- Kingbase-specific type mappings in resources

## Dependencies

### Internal
- `ds-core:base` - Base dialect interfaces
- May reference `ds-core:dialect:postgresql`

### External
- Kingbase JDBC driver

<!-- MANUAL: -->
