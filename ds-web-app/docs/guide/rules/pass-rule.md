# PassRule

**别名**：`pass`

若差异变动数据满足指定条件，该条数据将被跳过，不会出现在生成的脚本中。

```yaml
rules:
  - pass: one == 123123   # 满足条件的数据不生成
```

> 使用 [Spring Expression Language（SpEL）](https://docs.spring.io/spring-framework/docs/current/reference/html/core.html#expressions) 编写过滤条件，字段名直接作为变量引用。

> 本规则需要把数据查询出来后再逐行判断。若只想限定数据范围、希望被排除的数据根本不参与查询（大数据量表场景），
> 使用 [FilterRule](./filter-rule)，条件会直接拼接到查询语句的 `where` 上。
