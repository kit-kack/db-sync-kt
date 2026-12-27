<p align="center">
  <img src="ds-web-app/public/db.svg" width="88" height="88" alt="db-sync-kt logo" />
</p>

<h1 align="center">db-sync-kt</h1>
<h2 align="center">数据库增量脚本生成工具</h2>

**db-sync-kt** 用于对比开发库（dev）与测试库（test）的表结构和数据差异，按配置生成可直接执行的 DDL / DML SQL 脚本，并通过可视化界面完成配置、同步、差异查看与结果下载。

支持 MySQL、PostgreSQL、Oracle、Kingbase8、OceanBase（MySQL / Oracle 模式）、SQL Server，适用于环境迁移、发版前的数据库变更核对、测试环境数据同步等场景。

## 核心功能

- **结构同步**：对比表、字段、索引、外键等结构差异，生成 CREATE / ALTER DDL；可按需扩展到视图、函数、存储过程、触发器、序列，并支持为仅目标端存在的对象生成 DROP 语句。
- **数据同步**：按主键对比行数据，生成 INSERT / UPDATE / DELETE DML；支持增量同步与全量同步、复合主键、分组、关联、过滤、忽略、更新策略等规则。
- **差异可视化**：同步完成后生成差异报告，按表查看结构差异与数据明细，按对象查看 schema 对象差异，并汇总本次对比的表数、结构差异数、数据差异数和对象差异数。
- **SQL 文件管理**：自动保存本次生成的 SQL 文件，支持在线查看、复制与多种命名方式下载。
- **历史版本**：每次保存场景配置自动生成历史版本，支持版本查看、版本间对比、AI 差异说明及历史配置回滚到编辑区。
- **模块化与二次开发**：功能按场景模块组织，除通用数据库同步外，可按业务需要扩展新模块（内置「字典生成」作为示例模块），并支持通过模块配置与拦截器脚本进行定制。
- **扩展能力**：支持 Kotlin 脚本拦截器，对指定表的 SQL 生成过程进行自定义处理；支持类型映射覆写。
- **团队协作**：支持场景分组、导入导出、复制、访问权限控制、授权码邀请成员、多用户同时查看与编辑，以及用户、OAuth、AI 与提示词管理。

## 安装与使用

### 环境要求

- JDK 17
- Node.js + pnpm（构建时会编译前端页面并嵌入后端）
- Windows 使用 `gradlew.bat`，Linux / macOS 使用 `./gradlew`

### 1. 打包

打包为可执行 JAR（会同时构建并嵌入前端页面）：

```bash
./gradlew :ds-web-back:ds-sync-starter:shadowJar
```

产物位于 `ds-web-back/starter/build/libs/db-sync-ds-sync-starter-<version>-all.jar`。

### 2. 准备包外配置

JAR 不会打入 `application-local.yml`。将配置文件放在 JAR 同级目录（或同级 `config/` 目录），示例使用 H2 存储平台自身的数据：

```yaml
db-sync:
  schema: mysql
  superadmin:
    username: admin
    password: change-me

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

server:
  port: 11454
```

> 平台自身数据也可改用 MySQL 或 PostgreSQL：替换 `spring.datasource.*`，并将 `db-sync.schema` 设为对应的 `mysql` / `postgres`。示例中的管理员账号与密钥请按实际环境修改。

### 3. 启动服务

在 JAR 所在目录执行：

```bash
java -jar db-sync-ds-sync-starter-1.0.1-all.jar
```

如需将配置放在其他目录，可通过 `--spring.config.additional-location=file:/配置目录/` 指定。

启动后访问 `http://localhost:11454`（以 `server.port` 为准），使用配置中的超级管理员账号登录。

登录后按下方「典型使用流程」创建场景并开始同步。

## 典型使用流程

1. 创建场景并填写名称、分组，选择所需模块（如通用数据库同步、字典生成）。
2. 在顶部配置 dev 与 test 数据库连接并测试连接。
3. 在配置工作台中选择要同步的表，设置结构与数据范围，按需配置规则、拦截器和生成选项；也可直接切换到 YAML 模式编辑。
4. 保存配置并点击「启动」，实时查看同步进度与运行日志。
5. 在右侧文件列表查看生成的 SQL 文件和差异报告，按需下载或复制。
6. 如需回退或对比历史配置，在「历史版本」中查看差异并覆盖到本地编辑区。

## 支持的数据库

| 数据库 | 支持 |
|--------|------|
| MySQL | 支持 |
| PostgreSQL | 支持 |
| Oracle | 支持 |
| Kingbase8 | 支持 |
| OceanBase（MySQL / Oracle 模式） | 支持 |
| SQL Server | 支持 |

## 使用文档

- YAML 配置手册：[配置快速开始](ds-web-app/docs/guide/getting-started.md)
- 规则说明：[PrimaryKeysRule](ds-web-app/docs/guide/rules/primary-keys-rule.md)
- 编程 API：[代码入口](ds-web-app/docs/code/getting-started.md)
- 拦截器脚本：[拦截器](ds-web-app/docs/code/interceptor.md)
- 字典生成：[拉取字典数据](ds-web-app/docs/code/dict/fetch-data.md)、[生成字典 SQL](ds-web-app/docs/code/dict/gen-sql.md)
