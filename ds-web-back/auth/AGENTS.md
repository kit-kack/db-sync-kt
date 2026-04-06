<!-- Parent: ../AGENTS.md -->
<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# auth

## Purpose
Authentication module providing Sa-Token based authentication and authorization for the db-sync web application. Handles login, logout, permission checking, and user context management.

## Key Files

| File | Description |
|------|-------------|
| `auth/internal/` | Internal authentication implementations |
| `SaTokenConfiguration.kt` | Sa-Token configuration |
| `StpInterfaceImpl.kt` | Permission interface implementation |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `src/main/kotlin/com/kit/dbsync/web/auth/` | Authentication classes |
| `src/main/kotlin/com/kit/dbsync/web/auth/internal/` | Internal implementations |
| `src/main/resources/` | Configuration resources |

## For AI Agents

### Working In This Directory
- Uses Sa-Token for stateless JWT authentication
- Integrates with Spring Security filter chain
- Configuration in `application.yml` for token timeout, secret key

### Testing Requirements
- Unit tests for permission logic
- Integration tests with Sa-Token context

### Common Patterns
- Sa-Token `StpUtil` for login/logout/check
- Permission codes stored in JWT payload
- Thread-safe token context

## Dependencies

### External
- Sa-Token - Authentication framework
- Spring Boot - Integration

<!-- MANUAL: -->
