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

配置开发库（dev）与测试库（test）的数据源连接信息，公共参数可提取到 `base` 中。

```yaml
dataSource:
  base:                          # 公共参数，test/dev 可覆盖
    driverClassName:             # JDBC 驱动类名
    jdbcUrl:
    username:
    password:
    schema:                      # 可选，指定 schema
    dialect: mysql               # 数据库方言：mysql / postgresql / oracle / kingbase

  dev:                           # 开发环境（可覆盖 base 中的参数）
    jdbcUrl: jdbc:mysql://dev-host:3306/mydb
    username: dev_user
    password: dev_pass

  test:                          # 测试环境（可覆盖 base 中的参数）
    jdbcUrl: jdbc:mysql://test-host:3306/mydb
    username: test_user
    password: test_pass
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
  retain-old-file-count: 3       # 保留旧 SQL 文件的数量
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
| `retain-old-file-count` | `3` | 生成时保留的历史文件数量                                            |
| `diff-ignore-columns` | — | 全局忽略列，比对时跳过这些字段，可被 [IgnoreRule](./rules/ignore-rule) 继承 |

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

声明需要进行**数据同步**的表，支持直接列举表名或附加规则配置。

```yaml
data:
  - simple_table                 # 仅同步数据，无额外规则

  - table_with_rules:            # 附加规则配置
      rules:
        - ref: $.parent_id -> $.id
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
  base:
    driverClassName: com.mysql.cj.jdbc.Driver
    dialect: mysql
  dev:
    jdbcUrl: jdbc:mysql://localhost:3306/mydb
    username: root
    password: secret
  test:
    jdbcUrl: jdbc:mysql://localhost:3307/mydb
    username: root
    password: secret

generate:
  sql-output-style: lowercase
  update-statement: update
  table-data-sync: diff
  sql-file-split: true
  retain-old-file-count: 3
  diff-ignore-columns:
    - update_time
    - create_time

conf:
  - sys_dict:
      rules:
        - keys: dict_code,dict_type

data:
  - sys_dict
  - sys_menu:
      rules:
        - ref: $.parent_id -> $.id

structure:
  - sys_user
  - sys_role
```
