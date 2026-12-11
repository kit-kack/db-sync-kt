<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-09-19 | Updated: 2026-09-19 -->

# kernel-starter

## Purpose
The **engine implementation** module. It wires the `kernel-api` contracts to the concrete dialects and provides everything a caller needs to actually run a sync: the `DbKits` entry point, the configuration holder that builds the per-environment datasources, the sync pipeline, the SQL storage implementations, the event dispatcher, and the SQL-channel implementation.

Gradle project path: `:ds-core:ds-sync-kernel-starter` (the leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).

This is the module consumers depend on (`ds-test`, `ds-joyin-conf`, `ds-web-back/starter`, `ds-core/ext-script`), and it is the only `ds-core` module that pulls in every dialect.

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/`.

| File | Description |
|------|-------------|
| `core/DbKits.kt` | Programmatic entry point: `DbKits.execute(profile)` / `execute(configuration, ...)` / `execute(..., interceptorMap, ...)`; reads `sync-{profile}.yml` from the classpath; also declares `RunSqlCommand` and `CORE_PACKAGE` |
| `core/config/ConfigFlyweightImpl.kt` | Builds dev/test datasources, holds `generate` / `meta` config, wraps execution in a read-only transaction, resolves `sqlOutputStyle`, creates `SqlGenerator`s |
| `core/action/AdvancedActionImpl.kt` | `AdvancedAction` implementation: interceptor triggering plus delegation to the internal generation routines |
| `core/action/DefaultSqlChannel.kt` | `SqlChannel` implementation; writes generated SQL to every storage on the `sqlStorageDeque` |
| `core/action/SqlChannelCallback.kt` | `SqlChannelCallback` hook letting callbacks intercept `collect` (used for group coverage) |
| `core/sync/InternalSyncStructureAndData.kt` | The `syncStructureAndData` pipeline: `structure-auto-check`, per-table generate rules, data + structure passes |
| `core/gen/data/InternalDataOverride.kt`, `InternalGroupDataOverride.kt` | Legacy (non-`v2`) data-override routines |
| `core/gen/data/v2/InternalDataOverride.kt`, `InternalGroupDataOverride.kt` | Current row-by-row diff engine over `DataLoader`; merges dev/test rows by logical primary key |
| `core/gen/data/v2/GroupSqlChannelCallback.kt` | Group coverage callback: if one row in a group changed, the whole group is re-emitted |
| `core/gen/structure/InternalDiffTableStructure.kt` | Table-structure diff producing CREATE/ALTER DDL (BASIC / index structural re-match / foreign keys only; no triggers, no `configFlyweight` parameter) |
| `core/gen/structure/InternalDiffSchemaObjects.kt` | `diffTriggers` (schema-level trigger diff, one full `viewTriggers` per env, no cache; missing target tables detected via the `DatasourceHolder` table cache), `internalDiffSchemaObjects` (triggers + schema objects, collected through a namespace-bound `ObjectSqlChannel` obtained from `AdvancedAction`) |
| `core/action/ObjectSqlChannel.kt` | `SqlChannel` implementation whose namespace (`@sequence` / `@view` / `@function` / `@procedure` / `@trigger`) is fixed at construction; builds its own placeholder-table `SqlGenerator`, no table callback chain or grouped collection. Created via `AdvancedAction.objectSqlChannel(namespace)` |
| `core/gen/structure/StructureExecutionOrder.kt` / `IndexStructureMatcher.kt` | DDL namespace ordering (phases + FK Kahn topo, stored in `configFlyweight.attrs`), index structure pairing; unit tests under `src/test/kotlin` |
| `core/gen/storage/SqlStorage.kt` | Storage SPI (`doInitOnce`, `writeRawSql`, `doMerged`, `doCloseOnce`, ...) |
| `core/gen/storage/UseStorageExtension.kt` | The `SqlTemplate.useFileSqlStorage` / `useMemorySqlStorage` / `useSqlStorage` / `useDelegateSqlStorage` extension functions (Kotlin + Java overloads) |
| `core/gen/storage/WriterSqlStorage.kt` | Shared writer base: statement-type splitting, merge orchestration (DDL namespaces ordered by StructureExecutionOrder), `@xxx` namespace title comments, initial comment block |
| `core/gen/storage/writer/FileWriterSqlStorage.kt` | File storage: writes to `{user.dir}/sql/{profile}`, `{yyyy-MM-dd}-●latest●-{scene}.sql` naming, `file-limit` retention/renaming (old batches get `(001)`, `(002)`, ...) |
| `core/gen/storage/writer/MemoryWriterSqlStorage.kt` | In-memory storage |
| `core/gen/storage/DelegateSqlStorage.kt` | Fan-out to multiple storages |
| `core/config/table/ResolveTableListFn.kt`, `TableConfAnalyzer.kt` | Resolve the `data` / `structure` / `conf` / `dynamic` table lists and per-table rule config; also hosts `convertDynamicMapToGeneralList` / `convertGeneralListToDynamicMap`, the two-way converter between the public list form and the web UI's internal `dynamic` map. `init()` additionally computes the table FK topology order (`StructureExecutionOrder.compute`) into `configFlyweight.attrs` once the structure list is known |
| `core/config/utils/ReadDatasourceFn.kt`, `ReadDiffIgnoreColumnsFn.kt` | Config readers for datasources and global ignore columns |
| `core/config/interceptor/InterceptorRegistrySupport.kt`, `Usage.kt` | Interceptor registration and per-table usage resolution |
| `core/event/*.kt` | `DbEventDispatcher`, `DbEventListener`, `DefaultDbEventDispatcher`, `EventLogOutputHandler` |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/` | `DbKits` entry point |
| `src/main/kotlin/com/kit/dbsync/core/action/` | Action and channel implementations |
| `src/main/kotlin/com/kit/dbsync/core/config/` | Configuration holder, table-list analysis, interceptor support |
| `src/main/kotlin/com/kit/dbsync/core/sync/` | The YAML-driven sync pipeline |
| `src/main/kotlin/com/kit/dbsync/core/gen/` | Data diff (`data/`), structure diff (`structure/`), SQL storage (`storage/`) |
| `src/main/kotlin/com/kit/dbsync/core/event/` | Event dispatch and console logging |
| `src/test/kotlin` | Unit tests for pure structure-diff helpers (the only test source set under `ds-core/`) |
| — | This module has **no `src/main/resources`** |

## For AI Agents

### Working In This Directory
- Add **implementation** here, not interfaces — public contracts belong in `ds-core/kernel-api`.
- Dialect wiring is dynamic: `build.gradle.kts` walks `rootProject.allprojects` and adds every project whose path starts with `:ds-core:dialect:` as an `implementation` dependency. Dropping a new dialect directory is enough; do not edit that block to add one.
- Config keys are read through the typed `GenerateProperty` / `MetaProperty` / `CoreProperty` constants from `kernel-api`; add a key there first, then read it here.
- There is **no** `retain-old-file-count`, `async-enabled` or `console-theme` property — retention is governed by `meta.file-limit` (format `每天数量 最大保留天数 总数`). Do not document or implement those old keys.
- `Application`-style Spring wiring is **not** here; this module is usable from a plain JVM program via `DbKits`.

### Testing Requirements
- `src/test/kotlin` holds JUnit 5 / kotlin-test unit tests for the pure structure-diff helpers (normalizeDefinition, topoSort / StructureExecutionOrder, index structural matching); run `./gradlew :ds-core:ds-sync-kernel-starter:test`. Everything else under `ds-core/**` has no tests.
- Verify compilation with `./gradlew :ds-core:ds-sync-kernel-starter:compileKotlin`.
- Real verification requires live dev/test databases; run it through the `ds-joyin-conf` submodule tests or a scratch `sync-*.yml` profile in `ds-test`.

### Common Patterns
- `EnvHolder.of(Env.DEV to Env.TEST) { ... }` to build one resource per environment and execute against it with `executeWith(env) { ... }`
- `internal*` top-level functions called by `AdvancedActionImpl`, keeping the public interface thin
- Storage stack discipline: `sqlStorageDeque.addFirst(storage)` → run block → `doCloseOnce()` → `removeFirst()`
- `FileLimit.resolveFromText("30 7 -")` for retention; the `●latest●` marker is renamed to `(NNN)` on the next init

## Dependencies

### Internal
- `:ds-core:ds-sync-kernel-api` (declared `api`)
- **every** `:ds-core:dialect:*` project, added dynamically (`implementation`)
- transitively `:ds-core:ds-sync-base`

### External
Declared in `ds-core/kernel-starter/build.gradle.kts`:
- `org.mapdb:mapdb` - off-heap map storage used for large comparisons
- Spring JDBC / transaction support via the Spring Boot BOM
- `kit.kitool.*`, `kit.kotlin.logging` - version-catalog (`kit`) libraries

<!-- MANUAL: -->
