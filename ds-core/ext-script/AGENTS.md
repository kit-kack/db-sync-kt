<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-09-19 | Updated: 2026-09-19 -->

# ext-script

## Purpose
Kotlin script extension for the core engine: it compiles and evaluates Kotlin script strings at runtime and exposes them to the engine as `AdvancedAction` extension functions and as an `Interceptor`. This is what powers the web backend's **module templates / custom code** feature (`DICT_GEN`, `GENERAL_SYNC` script hooks) and the interceptor scripts.

Gradle project path: `:ds-core:ds-sync-ext-script` (the leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/ext/script/`.

| File | Description |
|------|-------------|
| `AdvancedActionExtension.kt` | `AdvancedAction.executeKotlinScript(script, attrs, uniqueId)` — compiles/caches/evaluates a script and unwraps its `ResultValue.Value`; `AdvancedAction.mockExecuteKotlinScript(block)` — runs a `Function<ScriptContext, Any?>` without any compilation, for local debugging |
| `ScriptContext.kt` | The `context` object visible inside scripts: `class ScriptContext(val advancedAction, val attrs) : AdvancedAction by advancedAction`, plus `sqlTemplate`. Because of delegation, scripts can call `context.fullDataOverride(...)` and the other action methods directly |
| `ScriptManager.kt` | `object ScriptManager`: the `BasicJvmScriptingHost` wrapper. `evalScript(script, context, uniqueId)` compiles with `SafeScriptCompilationConfiguration` (`dependenciesFromCurrentContext(wholeClasspath = true)` and a fixed `defaultImports` list) and evaluates with `providedProperties("context" to context)`. Caches `CompiledScript` by `uniqueId ?: script` behind a `Mutex`; `deleteScriptCachePrefix(prefix)` evicts cached entries |
| `ScriptInterceptor.kt` | `class ScriptInterceptor(support: ScriptInterceptorSupport)` implementing `Interceptor`: `handleDataGen` → `StatementType.DML`, `handleStructureGen` → `StatementType.DDL`. Runs the returned script with `attrs` augmented by `tableName`, `mode` and `statementType`, and treats a result of `true` as "handled, skip default generation". Also declares `typealias ScriptInterceptorSupport = (StatementType, GenerateMode) -> String?` |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/ext/script/` | The four files above; this module has a flat package |
| — | This module has **no `src/main/resources`** and **no `src/test`** |

## For AI Agents

### Working In This Directory
- Scripts see a **fixed default import set** defined by `defaultImportStatements` in `ScriptManager.kt` (`com.kit.dbsync.core.{action,config,config.rule,config.rule.impl,gen.core,result,result.builder,model,utils}.*` and `com.kit.dbsync.ext.*`, `com.kit.dbsync.ext.usetable.*`). If script code needs a new package, add it there — do not expect users to write imports.
- **`com.kit.dbsync.core.gen.core.*` is in that import list but that package no longer exists** (`SqlResultOutputHelper` was deleted in the Chain → SqlChannel refactor). A stale entry is harmless for compilation of this module but misleading; clean it up when touching this file.
- `uniqueId` is the compile-cache key. Callers that pass `null` get content-based caching, meaning **editing a script's text invalidates its cache automatically, but reusing a `uniqueId` across different script bodies will serve the stale compiled script** — call `ScriptManager.deleteScriptCachePrefix` after changing stored scripts.
- `ScriptContext` delegates to `AdvancedAction`, so script-visible API is exactly the `AdvancedAction` surface; keep that interface as the documented script API and update `ds-web-app/docs/code/advanced-action/kotlin-script.md` when it changes.
- The module declares `compileOnly` on `kernel-starter`: it is meant to be consumed by an application that already provides the engine.

### Testing Requirements
- No `src/test` source set; `ds-core/**` ships no unit-test suite.
- Verify compilation with `./gradlew :ds-core:ds-sync-ext-script:compileKotlin`.
- Script evaluation needs a full runtime classpath (Kotlin compiler embeddable is a real dependency, ~tens of MB) — exercise it through the web backend or `ds-test`, not in a unit test attempt.

### Common Patterns
- Extension function on the engine's public interface rather than a new service type
- `runBlocking { host.compiler(...) / host.evaluator(...) }` — the Kotlin scripting API is suspend-based, so the extension functions are blocking wrappers
- `ResultWithDiagnostics.valueOrThrow()` then match on `ResultValue.Value` to extract the script's return value
- `CompiledScript` cache keyed by script identity to avoid recompiling the same script on every row/table

## Dependencies

### Internal
- `:ds-core:ds-sync-kernel-starter` — declared **`compileOnly`**, so the consuming application supplies the engine at runtime

### External
Declared in `ds-core/ext-script/build.gradle.kts`:
- `org.jetbrains.kotlin:kotlin-scripting-jvm`, `kotlin-scripting-jvm-host`, `kotlin-compiler-embeddable`, `kotlin-scripting-compiler-embeddable` (version from `kit.versions.kotlin.core`)
- `org.jetbrains.kotlinx:kotlinx-coroutines-core`, `kotlinx-coroutines-jdk8` (declared `api`)

<!-- MANUAL: -->
