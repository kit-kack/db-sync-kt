# FilterRule

**别名**：`where`、`filter`、`filtered`、`filterBy`、`on`

使用 SpEL 表达式对输出结果进行筛选收集。与 [PassRule](./pass-rule) 不同，此规则不会跳过数据，而是将满足条件的数据追加到生成文件末尾单独展示。借助 [RelationRule](./relation-rule) 可联动收集关联表的变动数据。

```yaml
rules:
    - filter: one == 123123 # 满足条件的数据追加到输出末尾
```

## 与 PassRule 的区别

| 规则         | 满足条件时的行为                 |
| ------------ | -------------------------------- |
| `PassRule`   | **跳过**，不生成任何输出         |
| `FilterRule` | **收集**，统一追加到生成文件末尾 |
