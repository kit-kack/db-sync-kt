# 外部文件加载

CRITICAL: 当你遇到文件引用时（例如 @rules/general.md），使用你的读取工具按需懒加载，加载后视为强制性指令并在需要时递归遵循。

各后端模块有逐目录的 `AGENTS.md`（`ds-core/**`、`ds-web-back/**`），改哪个模块先看哪个模块的 AGENTS.md。

# 项目概览

db-sync-kt：数据库增量脚本生成工具。对比两个环境（dev/test）的表结构与数据，生成 DDL/DML SQL 脚本。支持 MySQL、PostgreSQL、Oracle、Kingbase。两种用法：程序化 `DbKits.execute()` 库调用；Spring Boot Web 应用（`ds-web-back`）。

# 命令（Windows 用 gradlew.bat；Gradle wrapper **9.6.1** / JDK 17 / Kotlin 2.4.0）

> ⚠️ **模块名陷阱**：`settings.gradle.kts` 把每个含 `build.gradle.kts` 的目录 include 后统一重命名为 `ds-sync-<目录名>`。
> 因此 **Gradle 路径里的叶子名带 `ds-sync-` 前缀，和目录名不一样**：目录 `ds-core/kernel-starter` → 项目 `:ds-core:ds-sync-kernel-starter`。
> 记忆时按目录名、书写时加前缀；拿不准先跑 `./gradlew projects`。

```bash
./gradlew projects                                            # 权威项目清单，路径记不准时先跑这个
./gradlew :ds-web-back:ds-sync-starter:bootRun                # 启动后端（在 starter 模块，不是 :ds-web-back）
./gradlew :ds-web-back:ds-sync-starter:shadowJar              # 打 uber JAR（README 里写的 :ds-web-back:shadowJar 是错的）
./gradlew :ds-core:ds-sync-kernel-api:compileKotlin           # 只验证核心库编译
./gradlew :ds-core:ds-sync-kernel-starter:compileKotlin

cd ds-web-app && pnpm install && pnpm dev    # 前端；pnpm-lock.yaml 是准的（yarn.lock 已过期，勿用）
pnpm build                                    # 前端构建（tsc -b && vite build && vitepress build docs）
pnpm lint                                     # ESLint
pnpm docs:dev                                 # VitePress 文档本地预览（docs/ 目录）
```

陷阱：

- **`./gradlew build` / `test` 会失败**，除非本地有可用数据库：测试全是按 `sync-*.yml` 连真实库的集成测试，没有 mock 套件。只验证编译用 `./gradlew compileKotlin` 或加 `-x test`。
- **仓库里没有 `ds-core:kernel` 这个项目**（已拆成 `kernel-api` + `kernel-starter`），**也没有 `ds-web-back:core`**（`core/` 目录只剩 h2/sql 运行时产物，无源码）。旧文档、旧脚本里的这两个路径都会直接报 "project not found"。
- **`ds-core/**` 下没有任何 `src/test`**，单元测试套件不存在；集成测试集中在 submodule 的 `ds-joyin-conf/src/test/kotlin/`。
- 前端没有测试脚本（vitest 已装但无 test script、无测试文件）。
- 一键打包前看下面"前后端内嵌"小节。

# 构建系统要点

- **模块自动发现**：`settings.gradle.kts` 递归扫描凡 `ds-*/**` 下含 `build.gradle.kts` 的目录自动 `include`，并把项目名改写为 `ds-sync-<目录名>`（见上方模块名陷阱）。新增模块只需放目录 + build 文件，不要手写 include。
- **版本目录叫 `kit`**（`versions.toml`），访问器是 `kit.versions.xxx` / `kit.plugins.xxx`，不是默认的 `libs`。
- `ds-core/kernel-starter/build.gradle.kts` 会动态把 `ds-core/dialect/` 下每个方言项目加为依赖——新增方言放目录即可自动生效。
- `ds-core/**` 下所有模块额外套用 `java-library` + `signing` + `com.vanniktech.maven.publish`（发布坐标 `io.github.kit-kack:db-sync-<模块目录名>`），这是根 `build.gradle.kts` 里按 `project.path.startsWith(":ds-core:")` 判定的。
- 方言通过 SPI 注册：`ds-core/dialect/{name}/src/main/resources/META-INF/services/com.kit.dbsync.core.dialect.DialectRegistrar`，参考 mysql 方言。
- `shadowJar` 已配置 `mergeServiceFiles()` 与 Spring 资源 AppendingTransformer（别删，否则 SPI/自动装配失效），并强制排除 `application-local.yml`。

# 模块地图（只列文件名看不出来的）

- `ds-core/`：核心库。
  - `base/`：抽象与模型（`Dialect`、`TableModel`、`Row`、`MetadataQuery`、`result/` SQL 生成器），`resources/type-mapping/` 是 4×4 方言间类型映射表。
  - `kernel-api/`：**纯接口与模型**（`AdvancedAction`、`SqlChannel`、规则 `Rule` 实现、`DataLoader`、`SqlTemplate`、配置属性定义），不依赖 Spring 运行时。
  - `kernel-starter/`：**引擎实现**（`DbKits` 入口、`ConfigFlyweightImpl`、同步流程、存储实现、Kotlin 脚本扩展），依赖 kernel-api + 全部方言。
  - `ext-script/`：`executeKotlinScript` / `ScriptContext` 脚本扩展。
  - `dialect/{mysql,postgresql,oracle,kingbase}/`：方言实现；kingbase 仅继承 postgresql 并改 Druid `dbType`，无自有 builder。
  - `ds-core/sql/` 是生成产物，勿手改。
- `ds-web-back/`：`starter/` 是唯一可运行的 Spring Boot 模块（mainClass `com.kit.dbsync.web.ApplicationKt`，含全部 api/service/model）；`auth/` Sa-Token 认证；`core/` 只剩 `application-local.yml` 与 h2/sql 运行产物，**没有源码也没有 build 文件**。
- `ds-web-app/`：React 19 + Vite 7 普通 SPA（`main.tsx` + `routes.tsx`，**不是** React Router framework mode，但依赖里带 `@react-router/dev`），Mantine 8 + Tailwind 4，Jotai 状态，Monaco 编辑 SQL。
- `ds-test/`：无源码的测试/运行载体模块，依赖 kernel-starter + ext-script 并引入四种 JDBC 驱动。
- `ds-joyin-conf/`：**git submodule**（内网 `192.168.60.25`，分支 main），存放各环境 sync 配置与生成的 SQL 产物（`sql/{develop,local,bohaipoc,晋商}/`）。clone 后需 `git submodule update --init`，否则目录为空（构建会跳过，不报错）。
- 仓库根 `sql/`、`ds-core/sql/`、`ds-web-back/core/{h2,sql}/` 均为运行产物目录，勿手改。

# 核心库使用（程序化入口）

- `DbKits.execute("profile") { ... }` 从**类路径**读 `sync-{profile}.yml`（profile 为 `default` 时读 `sync.yml`）。也可传 `configuration` 字符串直接给 YAML，或传 `interceptorMap` 注册拦截器。
- YAML 顶层节点只有三个由代码强定义：`dataSource`、`generate`、`meta`；表级配置用 `conf` / `structure` / `data` 三个列表。**`dynamic` 是 Web 端的内部存储格式**（上传 YAML 时由 `convertGeneralListToDynamicMap` 生成、供可视化编辑器使用，导出时再转回列表），属于内部实现，**不要写进用户文档或用户模板**。格式以 submodule 里的 `ds-joyin-conf/src/test/resources/sync-local.yml`、`sync-develop.yml` 为准。**README/CLAUDE.md 里的 `spring.datasource.test + tables.rules` 示例是旧格式，勿照抄。**
- `useFileSqlStorage` 把 SQL 写到 `{user.dir}/sql/{profile}`（可用 `targetDirname` 改名），文件名 `{yyyy-MM-dd}-●latest●-{ddl|dml|common}.sql`；`sql-file-split=true` 才拆 ddl/dml。**旧批次的保留数量由 `meta.file-limit` 控制（格式 `每天数量 最大保留天数 总数`），不存在 `retain-old-file-count` 配置项**，旧示例里的 `retain-old-file-count`、`async-enabled`、`console-theme` 均已是无效键。
- 文档见 `ds-web-app/docs/`（VitePress）。

# Web 后端本地运行

- `application.yml` 默认 include `core`/`web`/`local` profile，bootRun 不需要再传 `--spring.profiles.active=local`。
- `application-local.yml` 实际位置是 **`ds-web-back/core/src/main/resources/application-local.yml`**（不在 `starter/` 下），是"多余目录"的唯一用途。当前该文件指向 MySQL `localhost:3306/db_sync_engine`、端口 `11455`；H2 内嵌存储需按 README 自行改写。
- Web 自身建表脚本：`ds-web-back/starter/src/main/resources/db/schema-{mysql,postgres}.sql`（`db-sync.schema` 选择用哪个）。

# 前后端联调

- Vite dev server 把 `/api`、`/db-sync` 代理到 `VITE_APP_URL`（`ds-web-app/.env.development`，**当前指向 :11454**），而后端 local 端口是 **:11455**——联调前先对齐两边端口。
- **前后端内嵌**由 `ds-web-back/starter/build.gradle.kts` 末尾的 `configure<WebResourceEmbedExtension> { sourceDir = rootProject.file("ds-web-app") }` 控制，**当前提交里 `disabled` 那行被注释掉了**（README 说打包会自动编译前端，仅在插件默认值为不内嵌时不成立）。要前后端分离开发就把 `disabled = true` 取消注释。

# 页面验证（Playwriter）

前端（`ds-web-app`）没有测试脚本，**凡改动页面、路由、API 客户端后，必须用 Playwriter 在真实浏览器里验证**，不要只凭 `tsc` / `pnpm lint` 通过就宣称页面正常。也不要用 curl/webfetch 抓 SPA——拿到的是空 HTML 壳。

## 工具与前置

- 用 **`playwriter` CLI**（命令 `playwriter`，各人安装位置不同，不要在文档或脚本里写死路径；命令不存在时用 `npx playwriter@latest` 或 `bunx playwriter@latest`）。它通过浏览器扩展接管**用户现有的 Chrome**，复用登录态，不新开无头浏览器；不要改用 `playwright` 测试运行器或自己 `launch()` 新浏览器。
- **每个会话第一次使用前先完整执行 `playwriter skill`** 读文档（不要 `| head`），下面的规则都来自那里。
- 先把服务跑起来：后端 `./gradlew :ds-web-back:ds-sync-starter:bootRun`（:11455），前端 `cd ds-web-app && pnpm dev`（Vite 默认 :5173，以 `pnpm dev` 实际输出为准），并确认 `.env.development` 端口已对齐（见"前后端联调"）。
- 登录：Web 端走 Sa-Token，超管账号见 `application-local.yml` 的 `db-sync.superadmin`。用户 Chrome 里若已登录，直接用 `context.pages()` 复用该标签页，不要重新登录。

## 基本流程

```bash
playwriter skill                                   # 每会话一次，完整读
playwriter session new                             # 拿到 sessionId，后续 -s <id>
playwriter -s <id> -e 'state.page = await context.newPage(); await state.page.goto("http://localhost:5173/", { waitUntil: "domcontentloaded" }); console.log(state.page.url()); await snapshot({ page: state.page }).then(console.log)'
playwriter -s <id> -e 'await state.page.getByRole("button", { name: "保存" }).click(); console.log(await getLatestLogs({ page: state.page, sinceLastCall: true }))'
playwriter -s <id> -f ./scripts/verify-scene.js    # 多步骤脚本用 -f，与 -e 互斥
```

页面路由见 `ds-web-app/src/routes.tsx`：`/`、`/dashboard`、`/s/:sceneId`（场景编辑主页）、`/misc`、`/interceptor`、`/login`。

## 规则（违反即验证无效或污染用户浏览器）

- **observe → act → observe**：每一步只做一个动作，然后打印 `state.page.url()` + `snapshot({ page })` + `getLatestLogs({ page, sinceLastCall: true })` 确认效果；不要盲点一串。
- **先用 `snapshot()` 看结构，再决定点哪**；snapshot 输出的 locator 直接用，不要自己猜 CSS 选择器。只有排查样式/布局问题时才截图。
- **`-e` 一律单引号**（防止 bash 吞 `$`/反引号），JS 内部字符串用双引号或反引号；多行或含混合引号用 `-f file.js`。
- **没有默认 `page`**：先 `state.page = await context.newPage()` 并在同一次调用里 `goto`；所有 helper 都要显式传 `{ page: state.page }`。
- `goto` 用 `waitUntil: 'domcontentloaded'` + `waitForPageLoad({ page, timeout: 5000 })`，不要 `waitForEvent('load')`；等待用 `waitForSelector`，不要 `waitForTimeout` 硬等。
- **扩展模式下键盘输入前必须先 `click()` 目标元素**，否则文字可能打进 Chrome 地址栏。Monaco 编辑器同理：先 click 定位，再 `keyboard.type`。
- 点击超时不要换选择器硬试或 `force: true` / `dispatchEvent`——先 `snapshot({ search: /dialog|modal/i })` 找遮挡层。
- **禁止** `browser.close()` / `context.close()` / `bringToFront()` / `Network.clearBrowserCookies`；只关自己开的 `page`。自己加的 `request` / `response` 监听用完按事件名移除，不要 `removeAllListeners()`。
- 截图路径用**绝对路径**，且只能写会话 cwd（仓库根）或临时目录；需要回看时先 `resizeImageForAgent` 再读。
- 报告结论时区分"控制台无报错且 snapshot 看到预期元素"（已验证）和"仅接口返回 200"（未验证页面）。

# 仓库卫生 / 搜索陷阱

- `.claude/worktrees/` 下有两个完整的残留 worktree（bold-williams、kind-shtern），全局搜索会出现重复命中——**不要在里面改代码**。
- 仓库根有大量工具目录（`.dsh/`、`.omc/`、`.omo/`、`.codex/`、`.joyincode/`、`.reasonix/` 等），多数未纳入版本管理，搜索时容易被它们干扰。

# 既有文档导航

- `ds-web-app/docs/`：**面向使用者的正式文档（VitePress）**，`docs/guide/` 讲 YAML 配置、`docs/code/` 讲编程 API。代码改动影响用法时同步更新这里，并保持 `.vitepress/config.ts` 侧边栏与新增页面一致。
- `README.md`：运行方式总览（已知过时：shadowJar 任务路径、内嵌行为描述）。
- `CLAUDE.md`：更详细的架构说明；已知过时点：端口写的 8080、`:ds-web-back:core:shadowJar` 路径、`ds-core/kernel` 模块名、sync YAML 格式、`ds-web-back/mcp-server` 模块（已不存在）、"React Router framework mode"。与本文件或实际代码冲突时以代码为准。
- Git 提交风格：`feat(scope): 中文描述` / `fix(scope): ...`，scope 如 `core`、`web`。
