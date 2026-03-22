# GEN_SQL - 生成字典SQL

使用 Kotlin 代码自定义实现生成字典 SQL 的逻辑。

## context.attrs["data"] 结构

脚本执行时，`context.attrs["data"]` 为当前字典组的数据：

| 字段 | 类型 | 含义 |
|------|------|------|
| `code` | `String` | 字典组编码 |
| `name` | `String` | 字典组名称 |
| `children` | `List<Map<String, Any?>>` | 码值列表 |

`children` 中每项结构：

| 字段 | 类型 | 含义 |
|------|------|------|
| `code` | `String` | 码值 |
| `text` | `String` | 文本 |
| `sort` | `Any?` | 排序 |
| `id` | `Any?` | 码值 ID（可选） |

## 示例

```kotlin
val data = context.attrs["data"] as Map<String, Any?>
val groupCode = data["code"] as String // code: 字典组编码
val groupName = data["name"] as String // name: 字典组名称
val dictList = data["children"] as List<Map<String, Any?>>  // 码值列表
// 后续自定义处理上述参数来生成相关SQL...
```

脚本运行在 `executeKotlinScript` 环境中，可通过`context.advancedAction`来访问调用AdvancedAction的高阶方法, 见下例
```kotlin
val data = context.attrs["data"] as Map<String, Any?>
val groupCode = data["code"] as String
val groupName = data["name"] as String
val dictList = data["children"] as List<Map<String, Any?>>

context.advancedAction.runUseTable {

    useTable("tm_sttc_datalist")
        .lookupKeys( "clsno" to groupCode)
        .columnsWithDefault(/* ... */)
        .columnsWithForceOverride( "clsname" to groupName)
        .gen()

    dictList.forEach { dict ->
        useTable("tm_sttc_datadict")
            .groupKeys("clsno" to groupCode)
            .lookupKeys( "itemcode" to dict["code"])
            .columnsWithForceOverride(/* ... */)
            .columnsWithDefault(/* ... */)
            .gen()
    }
}
```