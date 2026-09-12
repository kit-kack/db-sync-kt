# UpdateRule

**别名**：`update`、`update-statement`

覆盖全局 `generate.update-statement` 配置，单独设置某张表的更新语句生成方式。

```yaml
rules:
  - update: update        # 更新差异字段
  - update: insert        # 转换为 DELETE + INSERT
  - update: update-full   # 更新全部字段
```

## 模式说明

| 模式 | 说明 |
|------|------|
| `update` | 仅生成差异字段的 UPDATE 语句 |
| `insert` | 将差异数据转换为 DELETE + INSERT 语句 |
| `update-full` | 生成更新全部字段的 UPDATE 语句 |

> 未配置 `UpdateRule` 时，继承 `generate.update-statement` 的全局配置。
>
> 与全局配置一样，取值只识别 `update` / `insert` / `update-full`（大小写不敏感，也接受外层尖括号写法如 `<update-full>`）；传入其它值会直接报错。
