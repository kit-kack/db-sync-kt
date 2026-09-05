# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**db-sync-kt** is a database incremental script generation tool that compares database schemas and data between environments (e.g., test vs dev) and generates corresponding DDL/DML SQL scripts. Supports MySQL, PostgreSQL, Oracle, and Kingbase.

## Commands

### Build & Run

```bash
# Build entire project
./gradlew build

# Run Spring Boot application (port 8080) — bootRun lives on the :core submodule
./gradlew :ds-web-back:core:bootRun

# Create uber JAR (includes embedded frontend)
./gradlew :ds-web-back:core:shadowJar

# Run single test class
./gradlew :ds-core:test --tests "com.kit.dbsync.core.YourTest"

# Run with specific profile
./gradlew :ds-web-back:core:bootRun --args='--spring.profiles.active=local'
```

`application-local.yml` is excluded from the shadow JAR (`ds-web-back/starter/build.gradle.kts`), so local secrets never ship — supply it externally at deploy time. Convenience scripts: `run-web-back.sh` (backend), `run-web-app.sh` (frontend).

### Frontend (ds-web-app/)

```bash
cd ds-web-app

pnpm install        # both pnpm-lock.yaml and yarn.lock exist; pnpm is canonical
pnpm dev            # Dev server
pnpm build          # Production build
pnpm lint           # ESLint check
pnpm docs:dev       # VitePress docs dev
```

For split frontend/backend dev, the web-resource-embed plugin must be disabled in `ds-web-back/starter/build.gradle.kts` (`configure<WebResourceEmbedExtension> { disabled = true }`) so the backend doesn't try to rebuild/embed the frontend.

## Architecture

### Module Structure

Gradle modules are auto-discovered: `settings.gradle.kts` recursively includes any `ds-*/**` directory containing a `build.gradle.kts`. Dropping a new directory with a build file under a `ds-` root registers it — no manual `include()` needed. All subprojects get the Kotlin, Spring Boot, and dependency-management plugins applied from the root build script.

```
ds-core/                          # Core library (no Spring dependency)
├── base/                         # Abstractions: Dialect, TableModel, SQL builders
├── kernel/                       # Sync engine: rule engine, actions, SQL generation
└── dialect/{mysql,postgresql,oracle,kingbase}/  # DB-specific implementations

ds-web-back/                      # Spring Boot web application
├── core/                         # REST API, services, MyBatis-Flex models; runnable module (bootRun/shadowJar)
├── auth/                         # Sa-Token authentication
├── ext/                          # Backend extensions
└── mcp-server/                   # MCP (Model Context Protocol) server

ds-web-app/                       # React 19 + TypeScript frontend (Mantine 8 UI)
├── src/pages/scene/              # Main feature: sync scenario management
├── src/store/                    # Jotai state atoms
└── src/api/                      # Axios API clients
```

### Key Architectural Patterns

**1. Dialect System (SPI-based)**
- `Dialect` interface in `ds-core:base` defines database-specific behavior
- Each dialect module registers via `META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar`
- SQL builders extend base builders: `InsertSqlBuilder`, `UpdateSqlBuilder`, `TableCreateSqlBuilder`, etc.

**2. Rule Engine**
Rules process tables in order: `Filter` → `Ignore` → `Pass` → `PrimaryKeys` → `Relation` → `Group` → `Generate`
- Define in YAML: `rules: { filter: "condition", generate: "template" }`
- Runtime rules can be passed programmatically to `DbKits.execute()`

**3. Two Entry Points**
- **Programmatic**: `DbKits.execute("profile") { syncStructureAndData() }` - standalone library usage
- **Web**: `Application.kt` - Spring Boot with embedded frontend

**4. Package Scanning**
- Core: `com.kit.dbsync.core` - scanned by `DbKits` using `AnnotationConfigApplicationContext`
- Web: `com.kit.dbsync.web` - scanned by Spring Boot alongside core package

## Configuration

### Core Sync Config (`sync-{profile}.yml`)

```yaml
spring:
  datasource:
    test: { jdbcUrl: "jdbc:mysql://...", username: "...", password: "..." }
    dev: { jdbcUrl: "jdbc:mysql://...", username: "...", password: "..." }

tables:
  - name: "user"
    rules:
      filter: "status = 1"           # Filter source rows
      primaryKeys: "id,tenant_id"    # Composite PK
```

### Web Local Config (`ds-web-back/starter/src/main/resources/application-local.yml`)

The web app persists its own config in an embedded H2 database, initialized from `classpath:db/schema-${db-sync.schema}.sql`:

```yaml
spring:
  datasource:
    driver-class-name: org.h2.Driver
    url: jdbc:h2:file:${user.dir}/h2/db-sync;MODE=MySQL
    username: sa
    password: pwd
  sql:
    init:
      schema-locations:
        - classpath:db/schema-${db-sync.schema}.sql
      mode: always
      encoding: UTF-8

db-sync:
  schema: mysql            # which schema-*.sql script to run
  superadmin:
    username: admin
    password: admin
  jwt-secret-key: your-secret

server:
  port: 8080
```

### Frontend Dev Config (`ds-web-app/.env.development`)

```
VITE_APP_URL=http://localhost:8080
```

## Database Support

| Database   | Dialect Module                        | Key Classes                                      |
|------------|---------------------------------------|--------------------------------------------------|
| MySQL      | `ds-core:dialect:mysql`               | `MySqlDialect`, `MysqlTableCreateSqlBuilder`     |
| PostgreSQL | `ds-core:dialect:postgresql`          | `PostgresqlDialect`, `PgTableCreateSqlBuilder`   |
| Oracle     | `ds-core:dialect:oracle`              | `OracleDialect`, `OracleTableCreateSqlBuilder`   |
| Kingbase8  | `ds-core:dialect:kingbase`            | `KingbaseDialect` (PostgreSQL-compatible)        |

## Working with the Code

### Adding a New Dialect
1. Create module `ds-core/dialect/{name}/`
2. Implement `Dialect` interface and `DialectRegistrar`
3. Create SQL builders extending base builders in `dialect/common/`
4. Register in `META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar`

### Adding a New Rule
1. Implement `Rule` interface in `ds-core/kernel-starter/config/rule/impl/`
2. Add rule parsing in `RuleResolver`
3. Update rule execution order in `ConfigFlyweight`

### Frontend Development
- Uses React Router 7 framework mode with `route.tsx` files
- Monaco Editor for SQL editing (configured in `initMonacoEditor.ts`)
- Web resource embedding: Frontend built and copied to `ds-web-back/starter/src/main/resources/static/` during Gradle build
