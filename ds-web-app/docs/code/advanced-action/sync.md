# 数据与结构同步

`AdvancedAction` 是 `useFileSqlStorage` / `useMemorySqlStorage` Lambda 内的 `this`（Java 中为 `Consumer<AdvancedAction>` 的参数），提供数据与结构的同步生成方法。

## 数据同步

### syncStructureAndData

根据 YAML 配置中的 `data` 和 `structure` 节点，自动执行全部同步逻辑，是最常用的入口方法。可传入 `interrupt` 回调在同步前插入自定义终止逻辑。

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
UseStorageExtensionKt.useFileSqlStorage(it, action -> {
    action.syncStructureAndData(null);
});
```
:::

### fullDataOverride

查询指定表在开发库的全部数据，生成全量覆盖 SQL（TRUNCATE + INSERT）。

::: code-group
```kotlin [Kotlin]
val chain = fullDataOverride("sys_dict")
output(chain)
```
```java [Java]
var chain = action.fullDataOverride("sys_dict");
action.output(chain, null);
```
:::

### diffDataOverride

比对开发库与测试库的数据差异，仅生成变更部分的 SQL。当测试库不存在该表时自动降级为全量覆盖。

::: code-group
```kotlin [Kotlin]
val chain = diffDataOverride("sys_dict")
output(chain)
```
```java [Java]
var chain = action.diffDataOverride("sys_dict", null);
action.output(chain, null);
```
:::

### manualDiffDataOverride

手动提供数据进行差异比对，适用于需要自定义数据来源的场景。

::: code-group
```kotlin [Kotlin]
// 仅提供 dev 数据，test 视为空
val chain1 = manualDiffDataOverride(table, devDataList)
output(chain1)

// 同时提供 dev 和 test 数据
val chain2 = manualDiffDataOverride(table, devDataList, testDataList)
output(chain2)
```
```java [Java]
// 仅提供 dev 数据，test 视为空
var chain1 = action.manualDiffDataOverride(table, devDataList, null);
action.output(chain1, null);

// 同时提供 dev 和 test 数据
var chain2 = action.manualDiffDataOverride(table, devDataList, testDataList, null);
action.output(chain2, null);
```
:::

### useDiffData

编程式 API：基于自定义查询对单表数据进行差异覆盖。按 `query` 设定的查询语句分别查询 dev/test 两个环境的数据，依据逻辑主键逐行对比差异，生成 delete/update/insert 增量 SQL 并写入当前 SQL 存储。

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

## 结构同步

### diffTableStructure

比对开发库与测试库的表结构差异，生成 DDL 脚本（CREATE / ALTER / ...）。

::: code-group
```kotlin [Kotlin]
val chain = diffTableStructure("sys_user")
output(chain)
```
```java [Java]
var chain = action.diffTableStructure("sys_user");
action.output(chain, null);
```
:::

### manualDiffTableStructure

手动提供表结构对象进行差异比对，`testTable` 为 `null` 时生成完整建表语句。

::: code-group
```kotlin [Kotlin]
val chain = manualDiffTableStructure(devTable, null)
output(chain)
```
```java [Java]
var chain = action.manualDiffTableStructure(devTable, null);
action.output(chain, null);
```
:::
