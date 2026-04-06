<!-- Generated: 2026-04-06 | Updated: 2026-04-06 -->

# db-sync-kt

## Purpose
Database incremental script generation tool that compares database schemas and data between environments (e.g., test vs dev) and generates corresponding DDL/DML SQL scripts. Supports MySQL, PostgreSQL, Oracle, and Kingbase databases.

## Key Files

| File | Description |
|------|-------------|
| `build.gradle.kts` | Root Gradle build configuration with Kotlin and Spring Boot plugins |
| `settings.gradle.kts` | Project structure definition with dynamic module loading |
| `versions.toml` | Centralized version catalog for dependencies |
| `CLAUDE.md` | Project-specific guidance for Claude Code |
| `README.md` | User documentation in Chinese |
| `gradlew` / `gradlew.bat` | Gradle wrapper scripts |

## Subdirectories

| Directory | Purpose |
|-----------|---------|
| `ds-core/` | Core library for database comparison and SQL generation (see `ds-core/AGENTS.md`) |
| `ds-web-back/` | Spring Boot web application backend (see `ds-web-back/AGENTS.md`) |
| `ds-web-app/` | React 19 + TypeScript frontend (see `ds-web-app/AGENTS.md`) |
| `ds-joyin-conf/` | Optional company-specific configuration submodule |
| `gradle/` | Gradle wrapper files |
| `h2/` | H2 database related files |
| `openspec/` | OpenSpec workflow configuration (see `openspec/AGENTS.md`) |
| `sql/` | SQL script storage and examples |

## For AI Agents

### Working In This Directory
- Run `./gradlew build` to build the entire project
- Use `./gradlew :ds-web-back:shadowJar` to create deployment JAR
- All modules are prefixed with `ds-` and loaded dynamically via `settings.gradle.kts`

### Testing Requirements
- Run `./gradlew test` for all tests
- Run `./gradlew :ds-core:test` for core module tests only

### Common Patterns
- Multi-module Gradle project with Kotlin DSL
- Version catalog in `versions.toml`
- Subprojects auto-apply Kotlin, Spring Boot, and dependency management plugins

## Dependencies

### External
- Kotlin 2.x - Primary language
- Spring Boot 3.x - Web framework
- MyBatis-Flex - ORM framework
- Sa-Token - Authentication library

<!-- MANUAL: -->
