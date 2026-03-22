# GroupRule

**别名**：`group`、`groupBy`

将数据按指定字段分组。若某组内任意一条数据发生变动，该组下所有数据将全量生成。

```yaml
rules:
  - group: id,name   # 按 id 和 name 字段分组
```

> 字段语法与 [PrimaryKeysRule](./primary-keys-rule) 一致。
