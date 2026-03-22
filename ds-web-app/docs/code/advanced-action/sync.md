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
```
```java [Java]
UseStorageExtensionKt.useFileSqlStorage(it, action -> {
    action.syncStructureAndData(null);
});
```
:::

### fullDataOverride

查询指定表在开发库的全部数据，生成全量覆盖 SQL（DELETE + INSERT）。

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
val chain = diffDataOverride("sys_dict", false)
output(chain)
```
```java [Java]
var chain = action.diffDataOverride("sys_dict", false);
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
val chain2 = manualDiffDataOverride(table, devDataList, testDataList, false)
output(chain2)
```
```java [Java]
// 仅提供 dev 数据，test 视为空
var chain1 = action.manualDiffDataOverride(table, devDataList);
action.output(chain1, null);

// 同时提供 dev 和 test 数据
var chain2 = action.manualDiffDataOverride(table, devDataList, testDataList, false);
action.output(chain2, null);
```
:::

## 结构同步

### diffTableStructure

比对开发库与测试库的表结构差异，生成 DDL 脚本（CREATE / ALTER）。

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
