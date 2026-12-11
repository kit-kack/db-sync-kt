# 数据与结构同步

`AdvancedAction` 是 `useFileSqlStorage` / `useMemorySqlStorage` Lambda 内的 `this`（Java 中为 `Consumer<AdvancedAction>` 的参数），提供数据与结构的同步生成方法。

::: warning 生成结果直接写入当前存储
所有 `*Override` / `diffTableStructure` 方法都**没有返回值**，生成的 SQL 会直接写入当前 `SqlStorage`（即 `useXxxSqlStorage` 指定的目标）。旧版本里的 `chain(...)` 收集器与 `output(chain)` 已经移除，请不要再按那种写法调用。
:::

## 数据同步

### syncStructureAndData

根据 YAML 配置中的表级配置（`dynamic` 或 `data` / `structure`）自动执行全部同步逻辑，是最常用的入口方法。可传入 `interrupt` 回调在同步前插入自定义终止逻辑（回调会拿到 `ConfigFlyweight`）。

::: code-group
```kotlin [Kotlin]
it.useFileSqlStorage {
    syncStructureAndData()
}

// 传入 interrupt 回调
it.useFileSqlStorage {
    syncStructureAndData { configFlyweight ->
        // 可在同步前检查配置，或抛出异常终止执行
    }
}
```
```java [Java]
UseStorageExtensionKt.useFileSqlStorage(it, null, null, false, action -> {
    action.syncStructureAndData(null);
});
```
:::

### fullDataOverride

查询指定表在开发库的全部数据，生成全量覆盖 SQL（清空 + INSERT），与 `generate.table-data-sync: full` 的效果一致。

::: code-group
```kotlin [Kotlin]
fullDataOverride("sys_dict")
```
```java [Java]
action.fullDataOverride("sys_dict", null);
```
:::

### diffDataOverride

比对开发库与测试库的数据差异，仅生成变更部分的 SQL。当测试库不存在该表时自动降级为全量覆盖。

::: code-group
```kotlin [Kotlin]
diffDataOverride("sys_dict")
```
```java [Java]
action.diffDataOverride("sys_dict", null);
```
:::

### manualDiffDataOverride

手动提供数据进行差异比对，适用于需要自定义数据来源的场景。数据用 [DataLoader](./data-loader) 承载：数据库表用 `DefaultDataLoader`，内存数据用 `CollectionDataLoader`，无数据用 `EmptyDataLoader`。

::: code-group
```kotlin [Kotlin]
// 仅提供 dev 数据，test 视为空
manualDiffDataOverride(table, CollectionDataLoader(devRowList))

// 同时提供 dev 和 test 数据
manualDiffDataOverride(
    table,
    CollectionDataLoader(devRowList),
    CollectionDataLoader(testRowList)
)
```
```java [Java]
// 仅提供 dev 数据，test 视为空
action.manualDiffDataOverride(table, new CollectionDataLoader(devRowList), null);

// 同时提供 dev 和 test 数据
action.manualDiffDataOverride(
    table,
    new CollectionDataLoader(devRowList),
    new CollectionDataLoader(testRowList),
    null
);
```
:::

::: tip 自建加载器时注意
差异比较是按逻辑主键归并两侧数据的，因此用 `CollectionDataLoader` 承载手工数据时，数据自身的顺序很重要。仓库内部（`useTable`、`UseDiffData`）都会先对数据做排序或按分组过滤，手工传入时建议自行保证顺序或先调用 `withOrder(主键列)`。
:::

### useDiffData

编程式 API：基于自定义查询对单表数据进行差异覆盖。按 `query` 设定的查询语句分别查询 dev/test 两个环境的数据，依据逻辑主键逐行对比差异，生成 delete/update/insert 增量 SQL 并写入当前 SQL 存储。

链式方法：

| 方法 | 说明 |
|------|------|
| `query { ... }` | **必填**，设置 dev/test 两个环境共用的查询语句；`[[表名]]` 会按各自环境的 schema 替换 |
| `keys(vararg columns)` | 指定逻辑主键列 |
| `ignore(vararg columns)` | 指定对比时忽略的列（仅影响比较，不影响生成内容） |
| `pass { it -> ... }` | 行级跳过过滤器，返回 `true` 的行不参与对比 |
| `groupKeys(vararg columns)` | 指定分组列，组内任一行变动则整组全量覆盖 |
| `compare { dev, test -> ... }` | 自定义行比较器，返回 `true` 表示两行视为一致 |
| `gen(sqlType) { generator, data -> ... }` | 覆盖指定 `SqlType` 的生成逻辑，返回空白字符串则不输出该语句 |
| `done()` | 执行对比并输出 SQL；未调用 `query` 会报错 |

显式设置与表规则（通过 `rule` 注册或 YAML 中配置的规则）的优先级：

- 逻辑主键：`keys` > `PrimaryKeysRule` > 表真实主键
- 忽略列：`ignore` 与 `IgnoreRule` 取并集，全局 `diff-ignore-columns` 始终生效
- 跳过行：`pass` 或 `PassRule` 任一命中即跳过该行
- 分组覆盖：`groupKeys` > `GroupRule`

::: code-group
```kotlin [Kotlin]
useDiffData("comm_text_resource")
    .query {
        start() + "select * from [[comm_text_resource]] where effective = true"
    }
    .keys("item_code")
    .pass { it["item_code"] == "mock" }
    .ignore("update_time")
    .gen(SqlType.BATCH_DELETE) { _, _ -> "" }
    .done()
```
```java [Java]
action.useDiffData("comm_text_resource")
    .query((op, env) -> op.start().plus("select * from [[comm_text_resource]] where effective = true"))
    .keys("item_code")
    .pass(row -> "mock".equals(row.get("item_code")))
    .ignore("update_time")
    .done();
```
:::

::: warning 查询需包含参与对比的全部列
`query` 的结果要包含所有参与对比的列（推荐 `select *`）。未查询到的列请通过 `ignore` 排除，否则比较时因缺少列值会报错。
:::

## 结构同步

### diffTableStructure

比对开发库与测试库的表结构差异，生成 DDL 脚本（CREATE / ALTER / ...）。开发库必须存在该表，否则直接报错；测试库不存在时相当于手工传入 `testTable = null`，即生成完整建表语句。

::: code-group
```kotlin [Kotlin]
diffTableStructure("sys_user")
```
```java [Java]
action.diffTableStructure("sys_user");
```
:::

### manualDiffTableStructure

手动提供表结构对象进行差异比对，`testTable` 为 `null` 时生成完整建表语句。

::: code-group
```kotlin [Kotlin]
manualDiffTableStructure(devTable, null)
```
```java [Java]
action.manualDiffTableStructure(devTable, null);
```
### diffSchemaObjects

对比当前 schema 下的**函数、存储过程、视图、序列**（不含表与触发器，触发器随表处理）并生成 DDL。按 `generate.structure-diff-items` 决定参与的对象类型，从两端的库中读取元数据；两端定义按规范化文本比较（忽略缩进、换行、空行与 MySQL 的 DEFINER），语句写入 `@sequence` / `@view` / `@function` / `@procedure` 分组，输出顺序为 序列 → 表 → 视图 → 函数 → 存储过程 → 触发器。

仅目标端存在的对象只在 `generate.structure-diff-drop=true` 时生成 DROP，否则仅在日志中计数。

::: code-group
```kotlin [Kotlin]
diffSchemaObjects()
```
```java [Java]
action.diffSchemaObjects();
```
:::

## SqlChannel

`channel(tableName)` 返回该表的 SQL 收集通道 `SqlChannel`，用于按 `SqlType` 主动收集并生成单条语句：

| 方法 | 说明 |
|------|------|
| `collect(sqlType)` | 无参数语句的收集（如 `SqlType.TRUNCATE`） |
| `collect(sqlType, params)` | 带参数语句的收集 |

同一个表名重复调用 `channel(...)` 会返回同一个通道实例；生成的 SQL 同样直接写入当前存储。

::: code-group
```kotlin [Kotlin]
// 收集该表的清空语句并输出
channel("sys_user").collect(SqlType.TRUNCATE)
```
```java [Java]
action.channel("sys_user").collect(SqlType.TRUNCATE);
```
:::
