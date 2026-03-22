# PassRule

**别名**：`pass`

若差异变动数据满足指定条件，该条数据将被跳过，不会出现在生成的脚本中。

```yaml
rules:
  - pass: one == 123123   # 满足条件的数据不生成
```

> 使用 [Spring Expression Language（SpEL）](https://docs.spring.io/spring-framework/docs/current/reference/html/core.html#expressions) 编写过滤条件，字段名直接作为变量引用。

## 与 FilterRule 的区别

| 规则 | 满足条件时的行为 |
|------|----------------|
| `PassRule` | **跳过**，不生成任何输出 |
| `FilterRule` | **收集**，追加到生成文件末尾 |
