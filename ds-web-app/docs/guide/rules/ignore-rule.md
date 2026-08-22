# IgnoreRule

**别名**：`ignore`

对比数据时忽略指定字段的差异，这些字段不会参与差异比较，也不会出现在 UPDATE 差异语句中；INSERT / DELETE 仍按整行数据正常生成。此规则会继承全局的 `diff-ignore-columns` 属性。

```yaml
rules:
  - ignore: one,two   # 忽略 one 和 two 字段
```

> 字段语法与 [PrimaryKeysRule](./primary-keys-rule) 一致，支持 `!field` 排除写法。
