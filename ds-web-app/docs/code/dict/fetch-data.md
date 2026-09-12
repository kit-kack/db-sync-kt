# FETCH_DATA - 拉取字典数据

提供 SQL 去查询字典缓存，用于页面快速选择和匹配。

## 查询列说明

| 列别名 | 含义 |
|--------|------|
| `gcode` | 字典组编码 |
| `gname` | 字典组名称 |
| `code` | 码值 |
| `text` | 文本 |
| `sort` | 排序 |
| `id` | 码值 ID（可选） |

## 示例

```sql
select g.clsno as gcode, -- gcode: 字典组编码
       g.clsname as gname, -- gname: 字典组名称
       d.itemcode as code, -- code: 码值
       d.cnname as text,  -- text: 文本
       d.orderno as sort, -- sort: 排序
       null as id         -- id: 码值id(可选)
from tm_sttc_datalist g
left join tm_sttc_datadict d on d.clsno = g.clsno
WHERE d.itemcode is not null or d.cnname is not null
```

- SQL 结果会被工具缓存，用于前端字典下拉选择和码值反查。
- 表名支持 `[[tableName]]` 写法，工具会按当前环境的 schema 自动替换为 `schema.tableName`（未配置 schema 时保持原表名），详见 [`[[tableName]]` 语法](../sql-template#tablename-语法)。
