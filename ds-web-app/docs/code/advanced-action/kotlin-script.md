# Kotlin 脚本

拦截器脚本同样基于本页的脚本引擎运行，参见[拦截器](../interceptor)。

## executeKotlinScript

在运行时动态执行 Kotlin 脚本字符串，脚本内可通过 `context.advancedAction` 调用所有 `AdvancedAction` 方法。`uniqueId` 用于查找编译缓存，可传 `null`（以脚本内容为缓存标识）。

::: code-group
```kotlin [Kotlin]
executeKotlinScript(
    script = """
        context.advancedAction.fullDataOverride("sys_dict")
    """.trimIndent(),
    attrs = mapOf("key" to "value"),
    uniqueId = null
)
```
```java [Java]
AdvancedActionExtensionKt.executeKotlinScript(action,
    "context.advancedAction.fullDataOverride(\"sys_dict\")",
    Map.of("key", "value"),
    null
);
```
:::

`ScriptContext` 同时委托了 `AdvancedAction`，因此脚本内也可以直接调用 `context.xxx(...)` 访问 AdvancedAction 的方法，并且可通过 `context.sqlTemplate` 访问 SqlTemplate。

## mockExecuteKotlinScript

在不执行真实脚本编译的情况下，通过 `Function<ScriptContext, Any?>` 模拟脚本执行，便于本地调试。

::: code-group
```kotlin [Kotlin]
mockExecuteKotlinScript { context ->
    val data = context.attrs["data"] as Map<String, Any?>
    context.advancedAction.fullDataOverride("sys_dict")
}
```
```java [Java]
AdvancedActionExtensionKt.mockExecuteKotlinScript(action, context -> {
    Map<String, Object> data = (Map<String, Object>) context.getAttrs().get("data");
    context.getAdvancedAction().fullDataOverride("sys_dict");
    return null;
});
```
:::
