<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# ds-web-back

## Purpose
Spring Boot web application exposing the REST API for database synchronization: scene/module management, database configuration, sync execution with SSE progress, dictionary generation, and user/invite administration. It serves the built frontend and can be packaged as a standalone uber-JAR with the frontend embedded.

## Key Files

| File | Description |
|------|-------------|
| `starter/build.gradle.kts` | The runnable module: shadow JAR configuration, JDBC drivers, MyBatis-Flex, and the `WebResourceEmbedExtension` block |
| `starter/src/main/kotlin/com/kit/dbsync/web/Application.kt` | Spring Boot entry point (`mainClass = com.kit.dbsync.web.ApplicationKt`) |
| `starter/src/main/resources/application.yml` | Includes the `core`, `web`, `local` profiles and configures Jackson/MyBatis-Flex |
| `core/src/main/resources/application-local.yml` | Local profile override (see the note below) |
| `auth/build.gradle.kts` | Authentication module build (Sa-Token) |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `starter/` | **The only runnable and the only source-bearing module**: `api/` controllers, `service/` services, `model/` MyBatis-Flex entities, `support/` helpers and OAuth clients, plus `resources/db/schema-*.sql` (see `starter/AGENTS.md`) |
| `auth/` | Sa-Token authentication: `SecurityService`, role model, server-side session wiring (see `auth/AGENTS.md`) |
| `core/` | **Not a Gradle project and has no source or build file.** It only holds `src/main/resources/application-local.yml` plus `h2/` and `sql/` runtime artifacts, and it is where the app used to be run from. Do not look for controllers here. |

**There is no `ds-web-back:core` Gradle project and no `ext/` or `mcp-server/` directory** — older docs mention all three; they no longer exist.

## For AI Agents

### Working In This Directory
- Main class: `com.kit.dbsync.web.ApplicationKt` in `ds-web-back/starter`; run it with `./gradlew :ds-web-back:ds-sync-starter:bootRun` (note the `ds-sync-` prefix on the leaf project name).
- Module source lives under `com.kit.dbsync.web` in `starter/`; `auth/` uses the same root package `com.kit.dbsync.web.auth` from a separate module, and both are scanned by the Spring Boot application class.
- Local configuration: `_local_` is included by default from `starter/src/main/resources/application.yml`, so `bootRun` needs no `--spring.profiles.active`. The actual `application-local.yml` on disk lives in `ds-web-back/core/src/main/resources/` (that directory's only real purpose) and currently points at MySQL with `server.port: 11455`.
- The app's own tables are initialized from `classpath:db/schema-${db-sync.schema}.sql`; the two scripts present are `schema-mysql.sql` and `schema-postgres.sql`. **The YAML seeded into `db_sync_module_template` in those scripts still advertises only mysql/postgresql**, while the engine also supports Oracle and Kingbase — keep that in mind before trusting seeded templates as complete.
- Frontend embedding is configured at the bottom of `starter/build.gradle.kts` via `configure<WebResourceEmbedExtension> { sourceDir = rootProject.file("ds-web-app") }`, currently **without** `disabled = true` (that line is commented out). Uncomment it for split frontend/backend development.
- `application-local.yml` and its `.yaml` / `.properties` variants are excluded from the shadow JAR so local secrets never ship.

### Testing Requirements
- There are no test sources under `ds-web-back/**`; `./gradlew :ds-web-back:ds-sync-starter:test` has nothing to run.
- Verify compilation with `./gradlew :ds-web-back:ds-sync-starter:compileKotlin` or build the JAR with `:ds-web-back:ds-sync-starter:shadowJar`.
- End-to-end verification is manual: start the backend and drive it from `ds-web-app` (`pnpm dev`), aligning `VITE_APP_URL` with the backend port.

### Common Patterns
- Controller-Service-Model layering; controllers under `api/`, business logic under `service/`
- MyBatis-Flex for ORM (`model/` entities) with an embedded H2 database for the app's own configuration
- Sa-Token server-side session authentication (`SecurityConfiguration`) with `@AdminVisit` / `@SuperAdminVisit` / `@UserVisit` annotation handlers for role checks
- Scene-scoped configuration: the sync engine is invoked per "scene" with its own YAML configuration stored in the database
- SSE (`/db-sync`) streams sync progress events to the frontend

## Dependencies

### Internal
- `:ds-core:ds-sync-kernel-starter` - Database sync engine (declared `api`)
- `:ds-core:ds-sync-ext-script` - Kotlin script execution for module/interceptor code
- `:ds-web-back:ds-sync-auth` - Authentication utilities

### External
Declared in `ds-web-back/starter/build.gradle.kts`:
- Spring Boot starters: web, validation, cache, AOP, Thymeleaf
- MyBatis-Flex (`mybatis-flex-spring-boot3-starter`, `mybatis-flex-kotlin-extensions`)
- H2 - embedded storage for the app's own configuration
- JNanoid - ID generation
- JDBC drivers (runtimeOnly): MySQL, PostgreSQL, Oracle (ojdbc11), Kingbase8

<!-- MANUAL: -->
