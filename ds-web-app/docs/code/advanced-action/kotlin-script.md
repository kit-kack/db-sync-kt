# Kotlin 脚本

## executeKotlinScript

在运行时动态执行 Kotlin 脚本字符串，脚本内可通过 `context.advancedAction` 调用所有 `AdvancedAction` 方法。

::: code-group
```kotlin [Kotlin]
executeKotlinScript(
    script = """
        context.advancedAction.fullDataOverride("sys_dict")
    """.trimIndent(),
    attrs = mapOf("key" to "value")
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

## mockExecuteKotlinScript

在不执行真实脚本编译的情况下，通过 `Consumer<ScriptContext>` 模拟脚本执行，便于本地调试。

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
});
```
:::
