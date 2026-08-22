# 代码入口

通过 `DbKits.execute` 加载 YAML 配置并进入代码执行上下文，再配合存储扩展函数指定输出目标。

## 加载配置

`DbKits.execute` 默认读取类路径下的 `sync.yml`；传入 `profile` 时读取 `sync-{profile}.yml`。也可以直接传入 YAML 字符串作为配置。

::: code-group
```kotlin [Kotlin]
// 读取类路径下的 sync.yml（默认 profile = "default"）
DbKits.execute {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}

// 读取类路径下的 sync-local.yml
DbKits.execute("local") {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}

// 直接使用 YAML 字符串作为配置
DbKits.execute(profile = "local", configuration = """
    dataSource:
      base:
        dialect: mysql
        # ...
""".trimIndent()) {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}
```
```java [Java]
// 读取类路径下的 sync.yml（默认 profile = "default"）
DbKits.execute("default", it -> {
    UseStorageExtensionKt.useFileSqlStorage(it, action -> {
        action.syncStructureAndData(null);
    });
});

// 读取类路径下的 sync-local.yml
DbKits.execute("local", it -> {
    UseStorageExtensionKt.useFileSqlStorage(it, action -> {
        action.syncStructureAndData(null);
    });
});

// 直接使用 YAML 字符串作为配置
DbKits.execute("local", """
    dataSource:
      base:
        dialect: mysql
        # ...
""", it -> {
    UseStorageExtensionKt.useFileSqlStorage(it, action -> {
        action.syncStructureAndData(null);
    });
});
```
:::

`DbKits.execute` 的回调参数 `it` 是 [SqlTemplate](./sql-template)，提供数据库查询与表结构查看能力。

调用 `useFileSqlStorage` / `useMemorySqlStorage` / `useSqlStorage` 后，Lambda 内的 `this`（Java 中为 `Consumer<AdvancedAction>` 的参数）是 AdvancedAction，提供数据与结构的同步生成方法。

> Java 中存储扩展函数以静态方法形式暴露，位于 `UseStorageExtensionKt` 类中。

## 存储扩展函数

| 函数 | 说明 |
|------|------|
| `useFileSqlStorage { }` | 将生成的 SQL 写入文件，可传入 `targetDirname` 指定输出目录 |
| `useMemorySqlStorage { }` | 将生成的 SQL 保存在内存中（可用于读取结果） |
| `useSqlStorage(SqlStorage) { }` | 使用自定义的 `SqlStorage` 实例 |
| `useDelegateSqlStorage(s1, s2) { }` | 同时输出到多个存储目标 |

## 初始注释块

`useFileSqlStorage` 与 `useMemorySqlStorage` 均支持传入 `initialCommentBlockFn` 在文件头部生成注释：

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
    () -> "-- 生成时间：" + System.currentTimeMillis(),
    null,
    false,
    action -> {
        action.syncStructureAndData(null);
    }
);
```
:::
