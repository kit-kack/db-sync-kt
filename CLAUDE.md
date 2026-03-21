# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**db-sync-kt** is a database incremental script generation tool that compares database schemas and data between environments (e.g., test vs dev) and generates corresponding DDL/DML SQL scripts.

## Commands

### Build & Run Backend

```bash
# Build the entire project
./gradlew build

# Run Spring Boot application (starts on port 8080)
./gradlew :ds-web-back:bootRun

# Package as uber JAR (recommended for deployment)
./gradlew :ds-web-back:shadowJar
```

### Run Tests

```bash
# Run all tests
./gradlew test

# Run tests for a specific module
./gradlew :ds-core:test
./gradlew :ds-web-back:test
```

### Frontend Development

```bash
# Navigate to frontend
cd ds-web-app

# Install dependencies
pnpm install

# Run development server
pnpm dev

# Build for production
pnpm build

# Lint code
pnpm lint
```

## Architecture

### Module Structure

- **ds-core**: Core library containing database comparison engine. Handles schema/data sync, SQL generation, and supports multiple dialects (MySQL, PostgreSQL, Oracle, Kingbase).
- **ds-web-back**: Spring Boot web application. Provides REST API, authentication (Sa-Token), and embeds the frontend via custom Gradle plugin.
- **ds-web-app**: React 19 + TypeScript frontend. Uses Mantine UI, React Router 7, Monaco Editor for SQL editing.
- **ds-joyin-conf**: Optional submodule for company-specific configuration.

### Key Components

**Core (`ds-core/src/main/kotlin/com/kit/dbsync/core/`)**:
- `DbKits.kt` - Main entry point; accepts YAML config and executes sync operations
- `config/` - Configuration loading, rule engine (filter, generate, group, ignore, pass, relation rules)
- `dialect/` - Database-specific SQL builders (MySql, Oracle, PostgreSQL, Kingbase)
- `action/` - Execution actions for structure and data synchronization

**Web Backend (`ds-web-back/src/main/kotlin/com/kit/dbsync/web/`)**:
- `api/` - REST controllers (AuthApiController, DbSyncApiController, ConfigController, etc.)
- `service/` - Business logic services
- `model/` - Data models using MyBatis-Flex
- `Application.kt` - Entry point; scans `com.kit.dbsync.core` and `com.kit.dbsync.web` packages

### Configuration

1. **Core sync config**: Create `sync-{profile}.yml` in `ds-core/src/test/resources/` or classpath
2. **Web local config**: Create `application-local.yml` in `ds-web-back/src/main/resources/`
3. **Frontend env**: Create `.env.development` in `ds-web-app/` with `VITE_APP_URL=http://localhost:8080`

### Database Support

The tool supports MySQL, PostgreSQL, Oracle, and Kingbase8 through dialect-specific SQL builders in `dialect/` packages.