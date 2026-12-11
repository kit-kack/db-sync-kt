# FilterRule

**别名**：`filter`、`where`

在读取数据时直接把条件拼接到查询语句的 `where` 上，只有满足条件的数据才会被读出并参与后续处理。

```yaml
rules:
  - filter: "status = 1 and deleted = 0"   # 只同步 status=1 且未删除的数据
```

两种别名等价，可任选其一：

```yaml
rules:
  - where: "status = 1 and deleted = 0"
```

## 与 PassRule 的区别

| | FilterRule | PassRule |
|---|---|---|
| 生效位置 | 数据库查询语句（`where` 条件） | 数据读出后逐行判断 |
| 判断语法 | 原生 SQL 条件片段 | SpEL 表达式 |
| 性能 | 被过滤的数据不会被读取，适合大数据量表的范围限定 | 需要把数据全部读出来再过滤 |
| 删除副作用 | 被过滤的数据在任何环境下都不参与对比，不会生成 DELETE | 同样不参与对比 |
| 多条配置 | 按 `and` 连接 | 任一命中即跳过该行 |

## 语法说明

- 参数是一段可直接放在 `where` 后面的原生 SQL 条件，例如 `status = 1`、`create_time >= '2024-01-01'`、`type in ('a','b')`。
- 条件按原样拼接，**不做参数绑定**，请不要在条件里写 `?` 占位符。
- 配置多条 `filter` 时按 `and` 连接，每条条件会被单独加括号，因此条件中的 `or` 不会破坏语义：

```yaml
rules:
  - filter: "type = 'a' or type = 'b'"
  - filter: "deleted = 0"
# 实际条件为 (type = 'a' or type = 'b') and (deleted = 0)
```

- 差异对比时，`dev` 和 `test` 两侧的查询都会追加该条件，因此条件里引用的字段需要在两个环境的表中都存在。
- 全量覆盖（`gen: <FULL>` 或 `table-data-sync: full`）时，只影响从 `dev` 查出的数据范围。
- 本规则只作用于数据同步，不影响表结构对比。
- 仅在按配置执行的数据同步（`diffDataOverride` / `fullDataOverride`）中生效；编程式的
  `manualDiffDataOverride` / `useDiffData` 由调用方自带查询或数据，不受本规则影响，需要时请在查询语句里直接写条件。

## 与其他规则共存

`filter` 与 `pass` 可以同时使用：`filter` 先在数据库层面收窄数据范围，`pass` 再对读出的数据逐行跳过。

```yaml
data:
  - order_info:
      rules:
        - keys: id
        - filter: "tenant_id = 1001"
        - pass: status == 'invalid'
```
