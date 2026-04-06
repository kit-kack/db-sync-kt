<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# kernel

## Purpose
Core synchronization engine implementing database comparison and SQL generation logic. Contains the main `DbKits` entry point, rule engine for filtering/transformation, sync actions, and SQL output handling.

## Key Files

| File | Description |
|------|-------------|
| `DbKits.kt` | Main API entry point with fluent DSL |
| `action/AdvancedAction.kt` | High-level sync action interface |
| `action/DiffContext.kt` | Context for database diff operations |
| `config/DatasourceHolder.kt` | DataSource management and routing |
| `config/rule/Rule.kt` | Rule engine core interfaces |
| `sync/InternalSyncStructureAndData.kt` | Structure and data sync implementation |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/action/` | Sync actions: AdvancedAction, DiffContext |
| `src/main/kotlin/com/kit/dbsync/core/config/` | Configuration: DatasourceHolder, SqlTemplate, rule engine |
| `src/main/kotlin/com/kit/dbsync/core/config/rule/` | Rule interfaces and resolution |
| `src/main/kotlin/com/kit/dbsync/core/config/rule/impl/` | Rule implementations: Filter, Generate, Group, Ignore, Pass, PrimaryKeys, Relation |
| `src/main/kotlin/com/kit/dbsync/core/event/` | Event system: DbEvent, FileEvent, handlers |
| `src/main/kotlin/com/kit/dbsync/core/gen/` | SQL generation: Chain, storage, writers |
| `src/main/kotlin/com/kit/dbsync/core/sync/` | Sync implementations: InternalSyncStructureAndData |
| `src/main/kotlin/com/kit/dbsync/core/utils/` | Graph utilities for dependency resolution |

## For AI Agents

### Working In This Directory
- `DbKits.execute("profile") { }` is the main entry point
- Rules are applied in order: Filter -> Ignore -> Pass -> PrimaryKeys -> Relation -> Group -> Generate
- Storage abstraction allows file, memory, or custom output destinations

### Testing Requirements
- Integration tests require database connections
- Use H2 for lightweight testing
- Test rule combinations thoroughly

### Common Patterns
- Fluent DSL with receiver functions
- Rule chain pattern for data processing
- Event-driven output handling
- Graph-based dependency resolution for table ordering
- Extension functions for storage configuration

## Dependencies

### Internal
- `ds-core:base` - All base types, interfaces, and utilities

### External
- Spring JDBC - Database operations
- Jackson - Configuration parsing

<!-- MANUAL: -->
