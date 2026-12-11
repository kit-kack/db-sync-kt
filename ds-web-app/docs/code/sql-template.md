# SqlTemplate

`SqlTemplate` 是代码入口的第一层对象（`DbKits.execute { it -> ... }` 中的 `it`），提供对开发库/测试库的 SQL 查询与表结构查看能力。

## 方法

### querySql

执行任意 SQL，返回原始行数据（字段名自动转小写）。可通过 `params` 传入命名参数（SQL 中使用 `:name` 占位），或直接传入 `SqlContext`。

::: code-group
```kotlin [Kotlin]
val rows: List<Map<String, Any?>> = querySql(Env.DEV, "select * from sys_user where status = 1")

// 带命名参数
val rows2 = querySql(Env.DEV, "select * from sys_user where id = :id", mapOf("id" to 1))

// 使用 SqlContext（同时携带 SQL 与参数）
val rows3 = querySql(Env.DEV, SqlContext().apply {
    sql.append("select * from sys_user where id = :id")
    params["id"] = 1
})
```
```java [Java]
List<Map<String, Object>> rows = it.querySql(Env.DEV, "select * from sys_user where status = 1");

// 带命名参数
List<Map<String, Object>> rows2 = it.querySql(Env.DEV, "select * from sys_user where id = :id", Map.of("id", 1));

// 使用 SqlContext（同时携带 SQL 与参数）
SqlContext context = new SqlContext();
context.getSql().append("select * from sys_user where id = :id");
context.getParams().put("id", 1);
List<Map<String, Object>> rows3 = it.querySql(Env.DEV, context);
```
:::

### querySqlWithTable

执行 SQL 并将结果包装为 `TableRow`，需指定表名以附带表结构信息（表结构固定取开发库）。同样支持 `params` / `SqlContext` 重载。

::: code-group
```kotlin [Kotlin]
val rows: List<TableRow> = querySqlWithTable(Env.DEV, "sys_user", "select * from sys_user")
```
```java [Java]
List<TableRow> rows = it.querySqlWithTable(Env.DEV, "sys_user", "select * from sys_user");
```
:::

### queryTableData

查询指定表的全部数据，等价于 `select * from tableName`。

::: code-group
```kotlin [Kotlin]
val rows: List<TableRow> = queryTableData(Env.DEV, "sys_user")
```
```java [Java]
List<TableRow> rows = it.queryTableData(Env.DEV, "sys_user");
```
:::

### viewTable

查看指定环境中某张表的结构，表不存在时返回 `null`。

::: code-group
```kotlin [Kotlin]
val table: Table? = viewTable(Env.TEST, "sys_user")
```
```java [Java]
Table table = it.viewTable(Env.TEST, "sys_user"); // 可能为 null
```
:::

### viewDevTable

查看开发库中某张表的结构，表不存在时直接抛出异常。

::: code-group
```kotlin [Kotlin]
val table: Table = viewDevTable("sys_user")
```
```java [Java]
Table table = it.viewDevTable("sys_user");
```
:::

### viewProcedures

查看指定环境下的全部存储过程（schema 级对象），返回 `List<DbProcedure>`，包含名称 `name`、完整定义 `source` 与备注 `comment`（数据库不提供时为 `null`）。目前 MySQL / PostgreSQL（含 Kingbase）/ Oracle 已实现，`source` 为建过程的完整语句：MySQL 取 `SHOW CREATE PROCEDURE`，PostgreSQL 取 `pg_get_functiondef`（仅 PostgreSQL 11+，低版本返回空列表），Oracle 由 `USER_SOURCE` 按行拼接（仅独立存储过程，不含包）。

::: code-group
```kotlin [Kotlin]
val procedures: List<DbProcedure> = viewProcedures(Env.DEV)
```
```java [Java]
List<DbProcedure> procedures = it.viewProcedures(Env.DEV);
```
:::

### viewTriggers

查看指定环境下的触发器，返回 `List<TableTrigger>`，包含所属表 `tableName`、触发器名 `triggerName`、触发时机与事件 `triggerEvent`（各方言原始文本）以及完整定义 `source`。不传 `tableName` 时返回当前 schema 下全部触发器。`source` 说明：MySQL 取 `SHOW CREATE TRIGGER`；PostgreSQL 取 `pg_get_triggerdef`（**不含触发器函数体**）；Oracle 由 `USER_SOURCE` 按行拼接。

::: code-group
```kotlin [Kotlin]
val all: List<TableTrigger> = viewTriggers(Env.TEST)
val ofTable: List<TableTrigger> = viewTriggers(Env.TEST, "sys_user")
```
```java [Java]
List<TableTrigger> all = it.viewTriggers(Env.TEST);
List<TableTrigger> ofTable = it.viewTriggers(Env.TEST, "sys_user");
```
:::

### viewFunctions / viewViews / viewSequences

查看指定环境下的全部函数 / 视图 / 序列，分别返回 `List<DbFunction>` / `List<DbView>` / `List<DbSequence>`，字段均为 `name`、`source`（完整定义语句）、`comment`（数据库不提供时为 `null`）。MySQL / PostgreSQL（含 Kingbase）/ Oracle 已实现，MySQL 没有序列，`viewSequences` 返回空列表。

| 对象 | MySQL | PostgreSQL | Oracle |
|------|-------|------------|--------|
| 函数 | `SHOW CREATE FUNCTION` | `pg_get_functiondef`，`name` 形如 `fn(integer, text)` 以区分重载；排除扩展自带函数 | `USER_SOURCE` 按行拼接（不含包内函数） |
| 视图 | `SHOW CREATE VIEW` | 由 `pg_get_viewdef` 拼成 `CREATE VIEW name AS ...`（不含物化视图） | `USER_SOURCE` 拼接，备注取 `USER_TAB_COMMENTS` |
| 序列 | — | `pg_sequences`（PG 10+）重建 `CREATE SEQUENCE`，**排除 serial / identity 列隐含的序列** | `USER_SEQUENCES` 重建，排除 identity 列的 `ISEQ$$_` 序列；11g 无 `START_WITH` 列时不输出 START WITH |

::: code-group
```kotlin [Kotlin]
val functions: List<DbFunction> = viewFunctions(Env.DEV)
val views: List<DbView> = viewViews(Env.DEV)
val sequences: List<DbSequence> = viewSequences(Env.DEV)
```
```java [Java]
List<DbFunction> functions = it.viewFunctions(Env.DEV);
List<DbView> views = it.viewViews(Env.DEV);
List<DbSequence> sequences = it.viewSequences(Env.DEV);
```
:::

## `[[tableName]]` 语法

在 SQL 中使用 `[[tableName]]` 包裹表名，工具会根据当前环境配置自动替换为 `schema.tableName`（若未配置 schema 则保持原表名）。

::: code-group
```kotlin [Kotlin]
querySql(Env.DEV, "select * from [[sys_user]]")
// 有 schema 时 → select * from public.sys_user
// 无 schema 时 → select * from sys_user
```
```java [Java]
it.querySql(Env.DEV, "select * from [[sys_user]]");
// 有 schema 时 → select * from public.sys_user
// 无 schema 时 → select * from sys_user
```
:::

## Env 枚举

| 值 | 含义 |
|----|------|
| `Env.DEV` | 开发环境（源库） |
| `Env.TEST` | 测试环境（目标库） |

## 方言支持

`dataSource.*.dialect` 可配置的方言由 `ds-core/dialect/` 下的 SPI 实现决定：

| 方言取值 | 说明 |
|----------|------|
| `mysql` | MySQL |
| `postgresql` | PostgreSQL |
| `oracle` | Oracle |
| `kingbase` | Kingbase8（人大金仓），复用 PostgreSQL 实现，仅数据库类型不同 |

## 相关 API

- [AdvancedAction](./advanced-action/sync) — 数据与结构的同步生成方法
- [DataLoader](./advanced-action/data-loader) — 差异比对时的行数据来源抽象
