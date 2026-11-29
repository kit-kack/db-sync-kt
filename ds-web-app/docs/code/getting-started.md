# 代码入口

通过 `DbKits.execute` 加载 YAML 配置并进入代码执行上下文，再配合存储扩展函数指定输出目标。

## 加载配置

`DbKits.execute` 默认读取类路径下的 `sync.yml`；传入 `profile` 时读取 `sync-{profile}.yml`。也可以直接传入 YAML 字符串作为配置，或传入 `interceptorMap` 注册拦截器（编程式注册的 `Interceptor` 接口不做介绍，Web 端请使用[拦截器](./interceptor)脚本方式）。

| 重载 | 说明 |
|------|------|
| `execute(profile = "default", interceptorMap = emptyMap()) { ... }` | 从类路径读取 `sync-{profile}.yml` |
| `execute(configuration: String, profile = "default", interceptorMap = emptyMap()) { ... }` | 直接使用传入的 YAML 字符串 |

`profile` 为空或等于 `default` 时读取的是 `sync.yml`（不带后缀）；找不到文件会抛出 `请在类路径下提供有效的{文件名}`。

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
DbKits.execute(configuration = """
    dataSource:
      base:
        dialect: mysql
        # ...
""".trimIndent()) {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}

// 注册拦截器（name 需与配置中 interceptor 引用的名称一致）
DbKits.execute("local", interceptorMap = mapOf("kit/version-check" to myInterceptor)) {
    it.useFileSqlStorage {
        syncStructureAndData()
    }
}
```
```java [Java]
// 读取类路径下的 sync.yml（默认 profile = "default"）
DbKits.execute("default", Map.of(), sqlTemplate -> {
    UseStorageExtensionKt.useFileSqlStorage(sqlTemplate, null, null, false, action -> {
        action.syncStructureAndData(null);
    });
});

// 读取类路径下的 sync-local.yml
DbKits.execute("local", Map.of(), sqlTemplate -> {
    UseStorageExtensionKt.useFileSqlStorage(sqlTemplate, null, null, false, action -> {
        action.syncStructureAndData(null);
    });
});

// 直接使用 YAML 字符串作为配置
DbKits.execute("""
    dataSource:
      base:
        dialect: mysql
        # ...
""", "local", Map.of(), sqlTemplate -> {
    UseStorageExtensionKt.useFileSqlStorage(sqlTemplate, null, null, false, action -> {
        action.syncStructureAndData(null);
    });
});
```
:::

> Java 中 `execute` 的 Lambda 是 `RunSqlCommand`、存储扩展函数的 Lambda 是 `Consumer<AdvancedAction>`，两者在 JVM 上都是 `void` 返回值，因此 Lambda 体内不需要 `return`。

`DbKits.execute` 的回调参数 `it` 是 [SqlTemplate](./sql-template)，提供数据库查询与表结构查看能力。

调用 `useFileSqlStorage` / `useMemorySqlStorage` / `useSqlStorage` 后，Lambda 内的 `this`（Java 中为 `Consumer<AdvancedAction>` 的参数）是 [AdvancedAction](./advanced-action/sync)，提供数据与结构的同步生成方法。

> Java 中存储扩展函数以静态方法形式暴露，位于 `UseStorageExtensionKt` 类中。

## 存储扩展函数

| 函数 | 说明 |
|------|------|
| `useFileSqlStorage { }` | 将生成的 SQL 写入文件，可传入 `targetDirname` 指定输出目录 |
| `useMemorySqlStorage { }` | 将生成的 SQL 保存在内存中（可用于读取结果） |
| `useSqlStorage(SqlStorage) { }` | 使用自定义的 `SqlStorage` 实例 |
| `useDelegateSqlStorage(s1, s2) { }` | 同时输出到多个存储目标 |

三者都支持以下参数：

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `initialCommentBlockFn` | `null` | 生成文件头部注释内容的回调 |
| `targetDirname` | `null`（使用 `profile`） | 输出目录名，仅 `useFileSqlStorage` 支持 |
| `manualClose` | `false` | 置为 `true` 时不自动关闭存储，需调用方手动关闭 |

### 文件输出位置与命名

`useFileSqlStorage` 把 SQL 写到 `{user.dir}/sql/{targetDirname ?: profile}`，文件名格式为 `{yyyy-MM-dd}-●latest●-{ddl|dml|common}.sql`：

- `generate.sql-file-split: true` 时按语句类型拆分为 `-ddl` / `-dml` 两个文件，否则合并为 `-common`
- 同一天再次运行时，上一批 `●latest●` 文件会被重命名为 `(001)`、`(002)`… 保留
- 旧文件的清理数量由 `meta.file-limit` 控制（格式 `每天数量 最大保留天数 总数量`）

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
