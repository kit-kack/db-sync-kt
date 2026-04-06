<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# core

## Purpose
Main web application module containing REST controllers, service layer, data models, and Spring Boot configuration. Handles HTTP requests, business logic, and embeds the frontend for standalone deployment.

## Key Files

| File | Description |
|------|-------------|
| `Application.kt` | Spring Boot application entry point |
| `api/AuthApiController.kt` | Authentication endpoints (login, logout, user info) |
| `api/DbSyncApiController.kt` | Main DB sync operation endpoints |
| `api/ConfigController.kt` | Configuration management APIs |
| `service/` | Business logic services |
| `model/` | MyBatis-Flex entity classes |
| `build.gradle.kts` | Shadow JAR and web resource embedding configuration |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/web/api/` | REST API controllers |
| `src/main/kotlin/com/kit/dbsync/web/service/` | Service layer implementations |
| `src/main/kotlin/com/kit/dbsync/web/model/` | Entity classes with MyBatis-Flex annotations |
| `src/main/kotlin/com/kit/dbsync/web/support/` | Support classes and utilities |
| `src/main/kotlin/com/kit/dbsync/web/support/oauth/` | OAuth integration support |
| `src/main/resources/db/` | Database migration scripts |
| `src/main/resources/static/` | Embedded frontend assets (generated) |
| `src/main/resources/templates/` | Thymeleaf templates |

## For AI Agents

### Working In This Directory
- Controllers use `@RestController` with Sa-Token authentication
- Services are Spring `@Service` beans
- Models use MyBatis-Flex active record pattern
- Frontend embedding happens at build time via Gradle plugin

### Testing Requirements
- Spring Boot tests with `@SpringBootTest`
- Mock MVC for controller testing
- H2 database for integration tests

### Common Patterns
- Controller-Service-Repository (via MyBatis-Flex) layering
- Sa-Token for stateless JWT authentication
- Configuration properties with `@ConfigurationProperties`

## Dependencies

### Internal
- `ds-core:kernel` - Database sync engine
- `ds-web-back:auth` - Authentication module

### External
- Spring Boot (web, validation, cache, AOP)
- MyBatis-Flex - ORM framework
- Sa-Token - Authentication
- Thymeleaf - Server-side templating

<!-- MANUAL: -->
