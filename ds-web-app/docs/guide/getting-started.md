# 快速开始

同步配置文件为 YAML 格式，包含五个顶级节点：`dataSource`、`generate`、`conf`、`data`、`structure`。

```yaml
dataSource: # 数据源配置
generate:   # 生成配置
conf:       # 表规则配置
data:       # 表数据同步
structure:  # 表结构同步
```

---

## dataSource

配置开发库（dev）与测试库（test）的数据源连接信息

```yaml
dataSource:
  dev:                           # 开发环境（可覆盖 base 中的参数）
    driverClassName: com.mysql.cj.jdbc.Driver             # JDBC 驱动类名
    jdbcUrl: jdbc:mysql://dev-host:3306/mydb              # JDBC url
    username: dev_user
    password: dev_pass
    schema:                      # 可选，指定 schema
    dialect: mysql               # 数据库方言：mysql / postgresql / oracle / kingbase

  test:                          # 测试环境（可覆盖 base 中的参数）
    jdbcUrl: jdbc:mysql://test-host:3306/mydb
    username: test_user
    password: test_pass
    # ...
```

---

## generate

控制 SQL 文件的生成行为。

```yaml
generate:
  include-schema: false          # 生成的 SQL 是否包含 schema 前缀
  sql-output-style: lowercase    # SQL 关键字大小写：lowercase / uppercase
  update-statement: update       # 更新语句处理方式：update / insert（转换为 delete+insert）
  table-data-sync: diff          # 数据同步模式：diff（差异覆盖）/ full（全量覆盖）
  sql-file-split: true           # 是否将 data 和 structure 的 SQL 拆分为独立文件
  support-batch-insert: false    # 是否支持批量INSERT
  batch-insert-size: 10          # 在上一条属性支持的情况下的批量INSERT数量
  diff-ignore-columns:           # 全局差异忽略列，对比时忽略这些字段的变化
    - update_time
    - update_by
    - create_time
    - create_by
```

### 字段说明

| 字段 | 默认值 | 说明                                                      |
|------|--------|---------------------------------------------------------|
| `include-schema` | `false` | 生成的 SQL 中是否带 schema 前缀                                  |
| `sql-output-style` | `lowercase` | SQL 关键字风格，`lowercase` 或 `uppercase`                     |
| `update-statement` | `update` | `update`：生成 UPDATE 语句；`insert`：转换为 DELETE + INSERT      |
| `table-data-sync` | `diff` | `diff`：差异/增量覆盖；`full`：全量覆盖                              |
| `sql-file-split` | `true` | 拆分后 data.sql 和 structure.sql 分开输出                       |
| `support-batch-insert` | `false` | 是否支持批量INSERT |
| `batch-insert-size` | `10` | 在上一条属性支持的情况下的批量INSERT数量 |
| `diff-ignore-columns` | - | 全局忽略列，比对时跳过这些字段，可被 [IgnoreRule](./rules/ignore-rule) 继承 |
|  |  |  |

---

## conf

为指定表配置规则，字段名请使用小写格式。规则详见 [规则文档](./rules/primary-keys-rule)。

```yaml
conf:
  - table_name:
      rules:
        - keys: id
        - ignore: update_time,create_time
```

---

## data

声明需要进行**数据同步**的表，直接列举表名（建议统一使用小写格式）。

```yaml
data:
  - simple_table 
```

---

## structure

声明需要进行**表结构同步**的表，工具将自动生成 DDL 脚本（CREATE / ALTER）。

```yaml
structure:
  - table_a
  - table_b
```

---

## 完整示例

```yaml
dataSource:
  dev:
    driverClassName: com.mysql.cj.jdbc.Driver
    dialect: mysql
    jdbcUrl: jdbc:mysql://localhost:3306/mydb
    username: root
    password: secret
  test:
    driverClassName: com.mysql.cj.jdbc.Driver
    dialect: mysql
    jdbcUrl: jdbc:mysql://localhost:3307/mydb
    username: root
    password: secret

generate:
  sql-output-style: lowercase
  update-statement: update
  table-data-sync: diff
  sql-file-split: true
  support-batch-insert: false
  diff-ignore-columns:
    - update_time
    - create_time

conf:
  - sys_dict:
      rules:
        - keys: dict_code,dict_type
  - sys_menu:
      rules:
        - ref: $.parent_id -> $.id

data:
  - sys_dict
  - sys_menu

structure:
  - sys_user
  - sys_role
```
