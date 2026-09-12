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
