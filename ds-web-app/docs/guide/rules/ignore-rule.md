# IgnoreRule

**别名**：`ignore`

对比数据时忽略指定字段的差异。但当其他字段存在差异时，被忽略的字段仍会随之覆盖生成。此规则会继承全局的 `diff-ignore-columns` 属性。

```yaml
rules:
  - ignore: one,two   # 忽略 one 和 two 字段
```

> 字段语法与 [PrimaryKeysRule](./primary-keys-rule) 一致，支持 `!field` 排除写法。
