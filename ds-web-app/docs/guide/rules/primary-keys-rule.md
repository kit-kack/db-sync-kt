# PrimaryKeysRule

**别名**：`keys`、`primaryKeys`

本工具主要根据表主键来定位开发和测试环境中的同一笔数据，从而进行后续的差异数据对比。由于一些表并不存在主键，需要通过此规则手动指定。

```yaml
rules:
  - keys: id,name         # id 和 name 字段联合作为主键
  - keys: <ALL>           # 所有字段均作为主键
  - keys: "!id,!name"     # 除 id 和 name 之外的所有字段作为主键
```

## 语法说明

| 语法 | 含义 |
|------|------|
| `field1,field2` | 指定多个字段 |
| `<ALL>` | 全部字段 |
| `!field` | 排除该字段 |
