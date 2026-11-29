# 拦截器

拦截器用于在引擎执行默认生成**之前**接管某张表的 SQL 生成：脚本返回 `true` 表示「这张表的这个环节已由脚本生成」，引擎跳过默认流程；返回 `false` 或 `null` 则继续默认生成。软删除、版本号自增、审计字段改写等与默认差异/全量生成策略不同的表，都通过拦截器处理。

拦截器以 **Kotlin 脚本**形式保存在 Web 服务中（`db_sync_interceptor` 表），在管理页面 `/interceptor` 维护，运行同步时由服务自动注册到引擎，无需编写代码或重启。

## 管理页面

左侧为拦截器列表（可拖拽排序），右侧为选中拦截器的编辑区：

| 字段 | 说明 |
|------|------|
| 名称 | 主键，场景配置中引用的名字。保存后可重命名 |
| 描述 | 场景配置选中该拦截器时的回显提示 |
| 统一参数 | 参数名 → 说明。声明后场景配置该拦截器时会按提示要求填写，脚本中通过 `context.attrs` 读取 |
| 拦截脚本 | 四个槽位，分别对应不同的生成环节，见下表 |

### 四个脚本槽位

| 槽位 | 触发环节 | 脚本内 `statementType` | 脚本内 `mode` |
|------|----------|------------------------|----------------|
| 数据-全量 | `fullDataOverride` | `DML` | `FULL` |
| 数据-差异 | `diffDataOverride` | `DML` | `DIFF` |
| 结构-全量 | 预留，当前同步流程不会触发 | `DDL` | `FULL` |
| 结构-差异 | `diffTableStructure` | `DDL` | `DIFF` |

槽位为空表示该环节不拦截，走默认生成。数据环节走全量还是差异由全局 `generate.table-data-sync` 与表规则 `gen: <FULL>/<DIFF>` 决定；`diffDataOverride` 发现测试端表不存在时会回落为全量，此时触发的是「数据-全量」槽位。

::: tip 页面提示语
「返回 true 时拦截当前表的 SQL 生成，脚本可通过 context 访问表名、参数等上下文信息」——指的就是这一规则。
:::

## 脚本上下文

脚本内通过 `context` 访问上下文，`ScriptContext` 委托了 `AdvancedAction`，因此也可以直接调用 `context.fullDataOverride(...)` 等方法。

| 内容 | 说明 |
|------|------|
| `context.attrs["tableName"]` | 当前表名（小写） |
| `context.attrs["mode"]` | `"FULL"` / `"DIFF"` |
| `context.attrs["statementType"]` | `"DML"` / `"DDL"` |
| `context.attrs[参数名]` | 场景配置中为该拦截器填写的参数值 |
| `context.advancedAction` | [AdvancedAction](./advanced-action/sync)，手动生成 SQL 的入口 |
| `context.sqlTemplate` | [SqlTemplate](./sql-template)，查询数据库与表结构 |

脚本语法、默认导入与缓存规则见 [Kotlin 脚本](./advanced-action/kotlin-script)。脚本的**最后一行表达式**即返回值，需要是 `true` 才算接管。

## 在场景中挂载

在场景的表配置弹窗中，为某张表添加拦截器并填写参数。保存后写入 YAML 的表级 `interceptor` 列表：

```yaml
conf:
  - comm_text_resource_item:
      interceptor:
        - '@kit/text-resource'       # 无参数：纯名称
        - '@kit/audit':               # 有参数：名称 + 参数映射
            effective-column: effective
```

- 名称忽略大小写，其余字符必须与管理页面中的名称逐字一致。
- 引用了不存在的拦截器不会报错，会被静默忽略——排查「拦截器不生效」先核对名称。
- 同一表配置多个拦截器时按书写顺序执行，任一脚本返回 `true` 即停止，后续不再执行。
- 也可以手写 YAML 上传，格式同上。

## 示例：软删除 + 版本号

目标表不做物理删除，差异对比出的新增/变更都写成「旧数据置 `effective = 0` + 新数据 `version_index = max + 1`」。只需填写「数据-差异」槽位：

```kotlin
import java.util.Collections

context.advancedAction.useDiffData(context.attrs["tableName"] as String)
    .query {
        // 只过滤有效数据
        start() + "select * from " + table() + " where effective = 1"
    }
    // 忽略id和版本号
    .ignore("id", "version_index", "effective")
    // 使用name作为逻辑主键进行比较
    .keys("type_code", "field_code")
    .gen(SqlType.DELETE) { _, _ -> "" }   // 不生成物理删除
    .gen(SqlType.UPDATE_DIFF) { sqlGenerator, (row, _) ->
        versionedInsert(sqlGenerator, row.sourceTableRow ?: row)
    }
    .gen(SqlType.INSERT) { sqlGenerator, row ->
        versionedInsert(sqlGenerator, row)
    }
    .done()

// 先按逻辑主键把旧行置 effective=0，再插入 version_index+1 的新行
fun versionedInsert(sqlGenerator: SqlGenerator, row: TableRow): String {
    val rows = Collections.singleton(row)
    return InsertSqlBuilder(sqlGenerator, rows).apply {
        prefixBuilder = DeleteSqlBuilder(sqlGenerator, listOf("id"), rows).apply {
            prefixBuilder = UpdateSqlBuilder(sqlGenerator, rows, manualMode = true).apply {
                where("type_code", "field_code")
                supplySql(Position.SET_ASSIGN, "effective", "0")
            }
        }
        supplySql(Position.VALUE, "version_index") { op, r ->
            with(op) {
                start() + "( select coalesce(max(version_index), 0) + 1 from " + table() +
                    " where field_code = " + param(r["field_code"]!!) + " )"
            }
        }
    }.output()
}

true   // 已接管，跳过默认差异生成
```

要点：

- 用 `useDiffData` 等**手动 API** 生成 SQL，它们不会再触发拦截器；脚本里调用 `diffDataOverride` / `fullDataOverride` / `diffTableStructure` 会再次触发自身形成递归。
- `SqlType`、`Position`、`InsertSqlBuilder` 等均在脚本默认导入范围内，`java.util.Collections` 需显式 import。
- 同步按表并发执行，同一脚本可能同时在处理多张表，不要在脚本中持有跨表的可变状态。

## 验证

1. 在场景中对目标表单独执行同步，查看生成的 SQL 文件。
2. 拦截脚本抛出异常会中断该表的同步并在进度中显示 `执行脚本异常：...`，根据信息修正脚本。
3. 返回值不是 `true`（例如最后一行是 `.done()` 返回的对象）时不会接管，产物仍是默认生成的 SQL。

## 注意事项

- 脚本编译缓存以脚本文本为键，保存修改后立即生效；但拦截器列表在服务端有缓存，直接改数据库不会立即生效，需通过页面保存。
- 「结构-全量」槽位当前不会被触发，留空即可。
- 拦截器由服务统一注册，对所有场景可见；场景只决定哪些表引用它。
