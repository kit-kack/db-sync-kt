<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# ds-web-back

## Purpose
Spring Boot web application providing REST API for database synchronization operations. Includes authentication (Sa-Token), database management, configuration APIs, and serves the embedded frontend. Can be packaged as a standalone uber-JAR with frontend included.

## Key Files

| File | Description |
|------|-------------|
| `starter/build.gradle.kts` | Main web module with shadow JAR configuration and web resource embedding |
| `starter/src/main/kotlin/com/kit/dbsync/web/Application.kt` | Spring Boot entry point |
| `auth/build.gradle.kts` | Authentication module configuration |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `starter/` | Main web module: REST controllers, services, models (see `starter/AGENTS.md`) |
| `auth/` | Authentication module with Sa-Token integration (see `auth/AGENTS.md`) |
| `ext/` | Extension module for additional features (see `ext/AGENTS.md`) |
| `sql/` | SQL storage directory with generated scripts |

## For AI Agents

### Working In This Directory
- Main class: `com.kit.dbsync.web.ApplicationKt`
- Configuration: Create `application-local.yml` for local development
- Frontend embedding: Uses custom `kitool-web-resource-embed` plugin
- To disable frontend embedding, set `disabled = true` in `WebResourceEmbedExtension`

### Testing Requirements
- Run `./gradlew :ds-web-back:core:test` for web tests

### Common Patterns
- Controller-Service-Model architecture
- MyBatis-Flex for ORM
- Sa-Token for stateless authentication
- Custom Gradle plugin embeds frontend from `ds-web-app/`

## Dependencies

### Internal
- `ds-core:kernel` - Database sync engine
- `ds-web-back:auth` - Authentication utilities

### External
- Spring Boot 3.x (web, validation, cache, AOP)
- MyBatis-Flex - ORM framework
- Sa-Token - Authentication library
- Thymeleaf - Template engine
- JNanoid - Nano ID generation

<!-- MANUAL: -->
