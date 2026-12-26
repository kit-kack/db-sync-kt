<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-09-19 -->

# auth

## Purpose
Authentication and role-authorization module for the db-sync web application. It provides a small role-based security abstraction plus the Sa-Token server-side session wiring, and a web exception handler that turns Sa-Token failures into JSON API responses.

## Key Files

Paths are relative to `src/main/kotlin/com/kit/dbsync/web/auth/`.

| File | Description |
|------|-------------|
| `SecurityService.kt` | The contract consumed by the web layer: `hasRoleForCurrentUser(role)`, `isLogin()`, `getNowUsername()`, `getNowOAuthPlatform()`, `getNowToken()`, `login(username, oauthPlatform)`, `encrypt(token, salt)` |
| `UserRole.kt` | The role model (`SUPER_ADMIN`, `ADMIN`, `USER`) |
| `UserRoleService.kt` | Role resolution used to build the security service |
| `Visit.kt` | The role-check annotations: `@AdminVisit`, `@SuperAdminVisit`, `@UserVisit` |
| `internal/SaTokenSecurityServiceImpl.kt` | `SecurityService` implementation backed by `StpUtil` |
| `internal/SecurityConfiguration.kt` | `WebMvcConfigurer` + Sa-Token configuration: the `SaTokenConfig` bean (`tokenStyle = "uuid"`), the `SaInterceptor` on `/api/**`, and the three `SaAnnotationHandlerInterface` implementations behind the `@*Visit` annotations |
| `internal/WebExceptionHandler.kt` | `@RestControllerAdvice` mapping auth exceptions to API error responses |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/web/auth/` | Public auth API: `SecurityService`, `UserRole`, `UserRoleService`, `Visit` annotations |
| `src/main/kotlin/com/kit/dbsync/web/auth/internal/` | Sa-Token implementation details: config, annotation handlers, exception handler |
| — | This module has **no `src/main/resources`** (configuration comes from the application's `application.yml` / `application-local.yml`) |

## For AI Agents

### Working In This Directory
- Authentication uses **server-side Sa-Token sessions** with UUID tokens, not JWT and not Spring Security: the filter chain is a Sa-Token `SaInterceptor` registered on `/api/**`. There is no Spring Security dependency — do not add `SecurityFilterChain` advice.
- This module does not read `${db-sync.jwt-secret-key}`; no extra signing-secret configuration is required. OAuth state signing uses an in-memory key generated randomly by `OAuthService` at startup, so service restarts invalidate in-flight OAuth callbacks.
- Token name is `db-sync-token`; `isReadBody = true` and `isReadCookie = false` (token comes from the body/header, not a cookie).
- Role checks go through the annotations in `Visit.kt` plus their `SaAnnotationHandlerInterface` beans; they call `SaCheckLoginHandler._checkMethod(null)` for the login assertion and throw `NotPermissionException("*")` on role mismatch. Add a new role by adding the role constant, an annotation, and a handler here.
- The role model is separate from the app's user table: `UserRoleService` / `SaTokenSecurityServiceImpl` in this module resolve the role, while `UserService` in `starter` owns persistence.

### Testing Requirements
- No test sources in this module (there are no tests anywhere under `ds-web-back/**`).
- Verify compilation with `./gradlew :ds-web-back:ds-sync-auth:compileKotlin` (note the `ds-sync-` leaf-name prefix).
- Behavioural verification requires running the app: call an `/api/**` endpoint without a token and expect the `WebExceptionHandler` response.

### Common Patterns
- Interface in the public package, Sa-Token specifics in `internal/`
- Sa-Token `StpUtil` for login/logout/token lookup inside the service implementation
- Authorization expressed as annotations on controller methods, resolved by `SaAnnotationHandlerInterface` beans
- `compileOnly` dependency on the engine means the consuming application provides the runtime

## Dependencies

### Internal
- `:ds-core:ds-sync-kernel-starter` - declared **`compileOnly`**; provides shared types and is supplied at runtime by the application

### External
Declared in `ds-web-back/auth/build.gradle.kts`:
- `cn.dev33:sa-token-spring-boot3-starter` (version from `kit.versions.sa-token`)
- `org.springframework.boot:spring-boot-starter-web` (declared **`compileOnly`**)

<!-- MANUAL: -->
