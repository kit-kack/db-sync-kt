# 外部文件加载

CRITICAL: 当你遇到文件引用时（例如 @rules/general.md），使用你的读取工具按需懒加载，加载后视为强制性指令并在需要时递归遵循。

各后端模块有逐目录的 `AGENTS.md`（`ds-core/**`、`ds-web-back/**`），改哪个模块先看哪个模块的 AGENTS.md。

# 项目概览

db-sync-kt：数据库增量脚本生成工具。对比两个环境（dev/test）的表结构与数据，生成 DDL/DML SQL 脚本。支持 MySQL、PostgreSQL、Oracle、Kingbase。两种用法：程序化 `DbKits.execute()` 库调用；Spring Boot Web 应用（`ds-web-back`）。

# 命令（Windows 用 gradlew.bat；Gradle 8.14.3 / JDK 17 / Kotlin 2.4.0）

```bash
./gradlew :ds-web-back:core:bootRun          # 启动后端（注意任务挂在 :core 子模块上，不是 :ds-web-back）
./gradlew :ds-web-back:core:shadowJar        # 打 uber JAR（同上，README 里写的 :ds-web-back:shadowJar 是错的）
./gradlew :ds-core:kernel:test --tests "Sync" # 跑单个测试类

cd ds-web-app && pnpm install && pnpm dev    # 前端；pnpm-lock.yaml 是准的（yarn.lock 已过期，勿用）
pnpm build                                    # 前端构建，同时会构建 VitePress docs
pnpm lint                                     # ESLint
```

陷阱：

- **`./gradlew build` / `test` 会失败**，除非本地有可用数据库。`ds-core:kernel` 的测试（`src/test/kotlin/Sync.kt` 等）全部是按 `sync-*.yml` 连真实 MySQL 的集成测试，没有 mock 套件。只验证编译用 `./gradlew compileKotlin` 或加 `-x test`。
- 前端没有测试脚本（vitest 已装但无 test script、无测试文件）。
- 一键打包前看下面"前后端内嵌"小节，当前仓库状态是不内嵌的。

# 构建系统要点

- **模块自动发现**：`settings.gradle.kts` 递归扫描凡 `ds-*/**` 下含 `build.gradle.kts` 的目录自动 `include`。新增模块只需放目录 + build 文件，不要手写 include。
- **版本目录叫 `kit`**（`versions.toml`），访问器是 `kit.versions.xxx` / `kit.plugins.xxx`，不是默认的 `libs`。
- `ds-core/kernel-starter/build.gradle.kts` 会动态把 `ds-core/dialect/` 下每个目录加为依赖——新增方言放目录即可自动生效。
- 方言通过 SPI 注册：`ds-core/dialect/{name}/src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar`，参考 mysql 方言。
- `shadowJar` 已配置 `mergeServiceFiles()` 与 Spring 资源 AppendingTransformer（别删，否则 SPI/自动装配失效），并强制排除 `application-local.yml`。

# 模块地图（只列文件名看不出来的）

- `ds-core/`：核心库。`base/` 抽象与 SQL builder，`kernel/` 同步引擎 + `DbKits` 入口，`ext-script/` useTable/ScriptContext 生成扩展，`dialect/{mysql,postgresql,oracle,kingbase}/` 方言实现。`ds-core/sql/` 是生成产物，勿手改。
- `ds-web-back/`：`core/` 是唯一可运行 Spring Boot 模块（mainClass `com.kit.dbsync.web.ApplicationKt`）；`auth/` Sa-Token 认证；`ext/` 目前没有源码。
- `ds-web-app/`：React 19 + Vite 7 普通 SPA（`main.tsx` + `routes.tsx`，**不是** React Router framework mode），Mantine 8 + Tailwind 4，Jotai 状态，Monaco 编辑 SQL。
- `ds-joyin-cli/`：骨架模块，暂无源码。
- `ds-joyin-conf/`：**git submodule**（内网地址 192.168.60.25），存放各环境生成的 SQL 产物（`sql/{dev,local,...}`）。clone 后需 `git submodule update --init`，否则目录为空（构建会跳过它，不报错）。
- 仓库根 `sql/` 与 `ds-core/sql/` 均为运行产物目录，勿手改。

# 核心库使用（程序化入口）

- `DbKits.execute("profile") { ... }` 从**类路径**读 `sync-{profile}.yml`（默认 `sync.yml`）。测试配置放 `ds-core/kernel-starter/src/test/resources/`。
- YAML 真实格式以 `ds-core/kernel-starter/src/test/resources/sync-local.yml` 为准：`dataSource.base/dev/test` + `generate` + `conf`/`structure`/`data` 列表。**README/CLAUDE.md 里的 `spring.datasource.test + tables.rules` 示例是旧格式，勿照抄。**
- `useFileSqlStorage` 把 SQL 写到 `{user.dir}/sql/{profile}`，文件名带日期与 `●latest●` 标记，默认只保留最近 3 批旧文件（`retain-old-file-count`）。

# Web 后端本地运行

- `application.yml` 默认 include `core`/`web`/`local` profile，bootRun 不需要再传 `--spring.profiles.active=local`。
- Web 自身建表脚本：`ds-web-back/starter/src/main/resources/db/schema-{mysql,postgres}.sql`。

# 前后端联调

- Vite dev server 把 `/api`、`/db-sync` 等代理到 `VITE_APP_URL`（`ds-web-app/.env.development`，**当前指向 :11454**），而后端 local 端口是 **:11455**——联调前先对齐两边端口。
- **前后端内嵌**由 `ds-web-back/starter/build.gradle.kts` 的 `WebResourceEmbedExtension` 控制，**当前提交为 `disabled = true`**（README 说打包会自动编译前端，仅在 `disabled = false` 时成立）。要出一体化 jar 先把它改回 `false`；前后端分离开发保持 `true`。

# 仓库卫生 / 搜索陷阱

- `.claude/worktrees/` 下有两个完整的残留 worktree（bold-williams、kind-shtern），全局搜索会出现重复命中——**不要在里面改代码**。

# 既有文档导航

- `README.md`：运行方式总览（注意其中 shadowJar 任务路径与内嵌行为描述已过时）。
- `CLAUDE.md`：更详细的架构说明；已知过时点：端口写的 8080、`:ds-web-back:shadowJar` 路径、sync YAML 格式、`ds-web-back/mcp-server` 模块（已不存在）、"React Router framework mode"。与本文件或实际代码冲突时以代码为准。
- Git 提交风格：`feat(scope): 中文描述` / `fix(scope): ...`，scope 如 `core`、`web`。
