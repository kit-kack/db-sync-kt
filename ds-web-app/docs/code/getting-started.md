# 代码入口

通过 `DbKits.execute` 加载 YAML 配置并进入代码执行上下文，再配合存储扩展函数指定输出目标。

::: code-group
```kotlin [Kotlin]
DbKits.execute {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}
```
```java [Java]
DbKits.execute(it -> {
    UseStorageExtensionKt.useFileSqlStorage(it, action -> {
        action.syncStructureAndData(null);
    });
});
```
:::

`DbKits.execute` 的回调参数 `it` 是 [SqlTemplate](./sql-template)，提供数据库查询与表结构查看能力。

调用 `useFileSqlStorage` / `useMemorySqlStorage` 后，Lambda 内的 `this`（Java 中为 `Consumer<AdvancedAction>` 的参数）是 AdvancedAction，提供数据与结构的同步生成方法。

> Java 中存储扩展函数以静态方法形式暴露，位于 `UseStorageExtensionKt` 类中。

## 存储扩展函数

| 函数 | 说明 |
|------|------|
| `useFileSqlStorage { }` | 将生成的 SQL 写入文件 |
| `useMemorySqlStorage { }` | 将生成的 SQL 保存在内存中（可用于读取结果） |
| `useDelegateSqlStorage(s1, s2) { }` | 同时输出到多个存储目标 |

## 初始注释块

两个函数均支持传入 `initialCommentBlockFn` 在文件头部生成注释：

::: code-group
```kotlin [Kotlin]
it.useFileSqlStorage(
    initialCommentBlockFn = { "-- 生成时间：${System.currentTimeMillis()}" }
) {
    syncStructureAndData()
}
```
```java [Java]
UseStorageExtensionKt.useFileSqlStorage(
    it,
    t -> "-- 生成时间：" + System.currentTimeMillis(),
    null,
    false,
    action -> {
        action.syncStructureAndData(null);
    }
);
```
:::
