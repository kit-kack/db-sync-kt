<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-09-19 | Updated: 2026-09-19 -->

# kernel-api

## Purpose
The **interface and model layer** of the sync engine. Everything here is meant to be depended on by callers, dialect modules and `kernel-starter`: the public action contract (`AdvancedAction`, `SqlChannel`), the rule framework, the configuration property definitions, the `SqlTemplate` facade, the `DataLoader` row-source abstraction, and the `useTable` DSL model. It contains no engine wiring and no Spring runtime configuration.

Gradle project path: `:ds-core:ds-sync-kernel-api` (the leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/`.

| File | Description |
|------|-------------|
| `core/action/AdvancedAction.kt` | Public action interface: `syncStructureAndData`, `fullDataOverride`, `diffDataOverride`, `manualDiffDataOverride`, `diffTableStructure`, `manualDiffTableStructure`, `diffSchemaObjects`, `useDiffData`, `runUseTable`, `channel` |
| `core/action/SqlChannel.kt` | `SqlChannel` — SQL collection channel with `collect(sqlType)` / `collect(sqlType, params)`; **replaced the former `Chain` API** |
| `core/action/DiffContext.kt` | Diff-context object passed into override calls |
| `core/config/SqlTemplate.kt` | Query/table-metadata facade handed to the `DbKits.execute` block (`querySql`, `querySqlWithTable`, `queryTableData`, `viewTable`, `viewDevTable`, `viewProcedures`, `viewTriggers`, `viewFunctions`, `viewViews`, `viewSequences`, `resolveSchema`) |
| `core/config/ConfigFlyweight.kt` | Configuration holder contract implemented by `ConfigFlyweightImpl` |
| `core/config/DatasourceHolder.kt` | Per-environment datasource holder |
| `core/config/property/CoreProperty.kt` | Top-level YAML nodes: `dataSource`, `generate`, `meta` |
| `core/config/property/GenerateProperty.kt` | Keys under `generate`: `include-schema`, `sql-output-style`, `update-statement`, `table-data-sync`, `sql-file-split`, `diff-ignore-columns`, `support-batch-insert`, `batch-insert-size`, `structure-auto-check`, `column-name-ignore-case`, `structure-diff-items`（默认 basic,index,foreignIndex，解析见 `StructureDiffItem.kt`）, `structure-diff-drop` |
| `core/config/property/MetaProperty.kt` | Keys under `meta`: `file-limit`, `file-start-content` |
| `core/config/property/DataSourceProperty.kt` | Keys under `dataSource` |
| `core/config/rule/Rule.kt` / `RuleHelper.kt` / `RuleContext.kt` / `RuleResolver.kt` | Rule framework: base class, registration helper, resolution context and resolver |
| `core/config/rule/impl/*.kt` | The eight shipped rules: `PrimaryKeysRule`, `IgnoreRule`, `PassRule`, `FilterRule`（SQL 层 where 条件）, `GenerateRule`, `UpdateRule`, `GroupRule`, `RelationRule` |
| `core/config/rule/impl/utils/ParseMultiColumnParam.kt` | Column-list parameter parsing: `a,b`, `<ALL>`, `!a,!b` |
| `core/config/rule/supplier/TableRuleSupplier.kt` | Supplies extra rules for a table at runtime (used by `UseDiffData` / `useTable`) |
| `core/gen/data/UseDiffData.kt` | Programmatic diff API: `query` / `keys` / `pass` / `ignore` / `groupKeys` / `compare` / `gen` / `done` |
| `core/gen/data/loader/DataLoader.kt` | Abstract row-source: `withOrder`, `withFilter`, `withCondition`（SQL 层 where 条件）, `count`, `fetch`, cascading `close`; plus `EmptyDataLoader` |
| `core/gen/data/loader/DefaultDataLoader.kt` | Database-backed loader: lazy cursor streaming for large tables, in-memory `CollectionDataLoader` under the small-data threshold |
| `core/gen/data/loader/CollectionDataLoader.kt` | In-memory collection loader |
| `core/utils/ValueCmpHelper.kt` / `ValueEqualsHelper.kt` | Value comparison/equality used by merge-based diffing |
| `ext/DbSyncDsl.kt` | `@DbSyncDsl` marker annotation |
| `ext/usetable/RunUseTable.kt` | `useTable` / `useQuery` DSL entry point and its recursive generation driver |
| `ext/usetable/MockTable.kt` / `QueryTable.kt` / `BaseTableOperation.kt` / `Func.kt` | The `useTable` DSL model (`lookupKeys`, `groupKeys`, `columnsWithDefault`, `columnsWithForceOverride`, `gen`, `export`) |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/core/action/` | Action and channel contracts |
| `src/main/kotlin/com/kit/dbsync/core/config/` | `SqlTemplate`, config holder contract, properties, interceptor SPI |
| `src/main/kotlin/com/kit/dbsync/core/config/rule/` | Rule framework and implementations |
| `src/main/kotlin/com/kit/dbsync/core/gen/data/` | `UseDiffData` and the `loader/` row-source abstraction |
| `src/main/kotlin/com/kit/dbsync/core/event/` | Event model fired by the engine (`DbEvent`, `SyncEvent`, `FileRefreshEvent`) |
| `src/main/kotlin/com/kit/dbsync/core/utils/` | Value comparison helpers |
| `src/main/kotlin/com/kit/dbsync/ext/usetable/` | `useTable` / `useQuery` DSL |
| — | This module has **no `src/main/resources`** |

## For AI Agents

### Working In This Directory
- This is the module to extend when you add a **new public capability or a new rule**: put the interface/model here so both programmatic and web callers can see it.
- Keep engine wiring out: `DbKits`, `ConfigFlyweightImpl`, `AdvancedActionImpl`, `DefaultSqlChannel`, storage implementations and `internalSyncStructureAndData` all live in `ds-core/kernel-starter`.
- Adding a rule means: add `XxxRule.kt` under `core/config/rule/impl/`, implement `RuleHelper.resolveRule`, annotate with `@Search([...])` for the YAML aliases, and wire it where rules are resolved — the docs page `ds-web-app/docs/guide/rules/` should be updated at the same time.
- Dependencies are public API-facing (`api(...)` in the build file): changing a signature here breaks `kernel-starter`, `ext-script` and the web backend.

### Testing Requirements
- No `src/test` source set in this module (only `kernel-starter` ships unit tests).
- Verify compilation with `./gradlew :ds-core:ds-sync-kernel-api:compileKotlin`.
- Behavioural verification requires a live database and is done through the `ds-joyin-conf` submodule.

### Common Patterns
- Interface + `internal` implementation pair (contract here, implementation in `kernel-starter`)
- `@Search([...])` annotations declare the accepted YAML aliases for each rule
- `RuleHelper<T>` companion objects parse the YAML scalar into a rule instance
- `DataLoader` composition: `withOrder(...).withFilter(...)` chains and cascading `close()`

## Dependencies

### Internal
- `:ds-core:ds-sync-base` - models, SQL builders, `SqlGenerator`, `SqlType`

### External
Declared in `ds-core/kernel-api/build.gradle.kts`:
- `kit.kitool.common`, `kit.kitool.console` - version-catalog (`kit`) libraries
- `cn.hutool:hutool-core`
- `kit.kotlin.logging` (`io.github.oshai:kotlin-logging-jvm`)
- Spring Boot BOM (platform) for managed Spring versions

<!-- MANUAL: -->
