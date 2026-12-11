<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-09-19 | Updated: 2026-09-19 -->

# starter

## Purpose
The runnable Spring Boot module of `ds-web-back` and the only one that contains application source. It hosts the REST controllers, the services that drive the sync engine, the MyBatis-Flex entities for the app's own storage, OAuth login support, and the packaged frontend.

Gradle project path: `:ds-web-back:ds-sync-starter` (the leaf project name comes from the directory, see the module-name rule in the root `AGENTS.md`).

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/web/`.

| File | Description |
|------|-------------|
| `Application.kt` | `@SpringBootApplication(scanBasePackages = [CORE_PACKAGE, WEB_PACKAGE])` + `@EnableScheduling` + `@EnableCaching` + `@MapperScan("com.kit.dbsync.web.model")`; `main()` calls `runApplication<Application>()`; `MyCommandRunner` prints the startup banner with `${server.port:8080}` |
| `api/AuthApiController.kt` | `/api` login/logout plus `/oauth` and `/oauth/callback` |
| `api/SceneApiController.kt` | `/api/scene` — scene CRUD, the app's main resource |
| `api/DbSyncApiController.kt` | `/api/dbsync` — trigger a sync and stream progress (SSE) |
| `api/DbSyncInterceptorController.kt` | `/api/db-sync-interceptor` — interceptor script definitions |
| `api/ScriptApiController.kt` | `/api/script` — module/script code execution |
| `api/ModuleTemplateApiController.kt` | `/api/template` — module templates |
| `api/GenFileApiController.kt` | `/api/file` — generated SQL file listing/content |
| `api/ConfigController.kt` | `/api/config` — global configuration items |
| `api/ResourceApiController.kt` | `/api/resource` and `/upload` — logos/backgrounds |
| `api/InviteApiController.kt`, `api/UserApiController.kt` | `/api/invite`, `/api/user` — invite codes and user administration |
| `service/DbSyncService.kt` | Bridges a scene's stored configuration to the core engine and reports progress |
| `service/SceneService.kt`, `SceneConfService.kt`, `SceneVisitService.kt` | Scene persistence, per-scene configuration, visit tracking |
| `service/ConfigService.kt`, `ModuleService.kt`, `InviteService.kt`, `UserService.kt`, `UserAuthService.kt` | Supporting domain services |
| `service/OAuthPlatformService.kt` | OAuth login orchestration |
| `support/Constants.kt`, `support/WebMisc.kt`, `support/DbSyncInitialCommentFn.kt` | API constants, web helpers, and the generated-file header comment function |
| `support/oauth/Github.kt`, `Gitee.kt`, `Gitlab.kt`, `OAuthPlatform.kt` | OAuth platform implementations |
| `model/*.kt` | MyBatis-Flex entities: `Scene`, `Module`, `ModuleTemplate`, `Config`, `Resource`, `User`, `Invite`, `InviteCode`, `DbSyncInterceptor`, `_attrs.kt` |
| `src/main/resources/application.yml` | Includes `core`, `web`, `local` profiles; sets Jackson date format/time zone and MyBatis-Flex `map-underscore-to-camel-case` |
| `src/main/resources/db/schema-mysql.sql`, `db/schema-postgres.sql` | App schema + seeded module templates; selected by `db-sync.schema` |
| `src/main/resources/templates/oauth-success.html` | Thymeleaf page shown after OAuth login |
| `src/main/resources/static/db.svg` | Static asset (the frontend build overwrites this directory when embedding) |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/web/api/` | REST controllers (all under `/api/**`) |
| `src/main/kotlin/com/kit/dbsync/web/service/` | Business services, including the engine bridge and OAuth |
| `src/main/kotlin/com/kit/dbsync/web/model/` | MyBatis-Flex entities mapped to the `db_sync_*` tables |
| `src/main/kotlin/com/kit/dbsync/web/support/` | Helpers, constants, OAuth clients |
| `src/main/resources/db/` | `schema-mysql.sql` / `schema-postgres.sql` |
| `src/main/resources/static/`, `templates/` | Frontend embedding target and Thymeleaf templates |
| — | No `src/test` exists anywhere under `ds-web-back/**` |

## For AI Agents

### Working In This Directory
- The application has **no `application-local.yml` of its own here**: the `local` profile is included by `application.yml`, and the file on disk lives in the non-module directory `ds-web-back/core/src/main/resources/`. Supply secrets through that file (it is excluded from the shadow JAR).
- Required local properties: `db-sync.superadmin.username` / `.password`, `db-sync.jwt-secret-key` (mandatory — `ds-web-back/auth` reads it at bean creation), `db-sync.schema` (picks the `db/schema-*.sql`), and `spring.datasource.*`.
- `@SpringBootApplication` scans **both** `com.kit.dbsync.core` (engine) and `com.kit.dbsync.web`, and `@MapperScan` covers `com.kit.dbsync.web.model`. A new mapper interface must live in or under that package.
- Entities are MyBatis-Flex `@Table("db_sync_*")` classes; when you add a column, update **both** `schema-mysql.sql` and `schema-postgres.sql` (they are kept in sync, and `schema-mysql.sql` shows the additive-`alter table ... add column if not exists` migration style used for existing installs).
- The seeded YAML inside `db_sync_module_template` (`GENERAL_SYNC/SYNC-YML`, `GENERAL_SYNC/META_YML`, `DICT_GEN`) is user-visible documentation of the sync config format — when the YAML contract changes (see `ds-core/kernel-api/.../config/property/`), update those `insert` statements too.
- **`dynamic` is an internal storage/UI format — never expose it in user-facing docs or in the seeded templates.** The public YAML surface is `conf` / `data` / `structure` (+ `disabled` inside a table's config). The round trip is implemented in `SceneConfService`:
  - on upload/import, `resolveConfiguration` splits `dataSource` into the per-environment conf entities and rewrites the table lists via `convertGeneralListToDynamicMap(config)` before saving the main conf — so the stored shape is `dynamic`;
  - when the visual editor saves, `getMergedConf` merges `generate` plus `convertDynamicMapToGeneralList(dynamicMap)` back into `conf` / `data` / `structure`;
  - `getMergedConfStr` dumps that merged map as the YAML shown/downloaded to users, which is why users only ever see the list form.
  Both converters live in `ds-core/kernel-starter/.../config/table/ResolveTableListFn.kt`.
- Controllers are protected by the `@AdminVisit` / `@SuperAdminVisit` / `@UserVisit` annotations from `ds-web-back/auth`; the Sa-Token interceptor only covers `/api/**`.
- Adding a file to `static/` is pointless while frontend embedding is active (the build replaces that directory). The toggle is in `../build.gradle.kts` (`WebResourceEmbedExtension.disabled`).

### Testing Requirements
- No test sources; nothing to run with `test`.
- Compile: `./gradlew :ds-web-back:ds-sync-starter:compileKotlin`; package: `./gradlew :ds-web-back:ds-sync-starter:shadowJar`.
- Manual verification requires a real database for the sync targets plus the app's own datasource; drive the UI with `pnpm dev` in `ds-web-app` and align `VITE_APP_URL` with `server.port`.

### Common Patterns
- Controller → Service → MyBatis-Flex entity, with the cache layer enabled (`@EnableCaching`, cache name `config` in `ConfigService`)
- Scene-scoped configuration: each scene stores its own YAML in `db_sync_scene.configuration`, and `DbSyncService` feeds it to `DbKits`
- Scheduled maintenance via `@EnableScheduling`
- Engine callbacks (`DbSyncInitialCommentFn`) supply the "generated at / by" header written into output SQL files

## Dependencies

### Internal
- `:ds-core:ds-sync-kernel-starter` (`api`) - the sync engine
- `:ds-core:ds-sync-ext-script` (`api`) - Kotlin script execution for module/interceptor code
- `:ds-web-back:ds-sync-auth` (`api`) - authentication and role checks

### External
Declared in `ds-web-back/starter/build.gradle.kts`:
- Spring Boot starters: web, validation, cache, AOP, Thymeleaf
- MyBatis-Flex `1.11.4` (`mybatis-flex-spring-boot3-starter`, `mybatis-flex-kotlin-extensions`)
- `com.h2database:h2` - embedded storage for the app's own configuration
- `com.aventrix.jnanoid:jnanoid` - ID generation
- JDBC drivers (`runtimeOnly`): Kingbase8, MySQL, Oracle ojdbc11, PostgreSQL

<!-- MANUAL: -->
