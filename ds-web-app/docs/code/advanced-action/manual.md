# 手动生成

## chain / output

`chain` 创建一个数据收集容器，`output` 将收集到的数据转换为 SQL 输出。`SqlBuilderCallback` 为 `Consumer<SqlBuilder>`，可传 `null`。

::: code-group
```kotlin [Kotlin]
val chain = chain("sys_user")
// 收集 批量插入SQL
chain.collect(SqlType.BATCH_INSERT, emptyList())
// 最终统一输出SQL
output(chain)
```
```java [Java]
var chain = action.chain("sys_user");
// 收集 批量插入SQL
chain.collect(SqlType.BATCH_INSERT, Collections.emptyList());
// 最终统一输出SQL
action.output(chain, null);
```
:::

## runUseTable

> 为`useTable`方法提供运行环境，手动提供数据生成SQL

- 这里给出下面示例中的`mock_menu`表结构及模拟数据
```sql
create table mock_menu
(
    id        varchar(32)  not null primary key,
    code      varchar(256) null comment '菜单编码',
    name      varchar(256) null comment '菜单名称',
    sort      int          null comment '排序',
    parent_id varchar(32)  null comment '父菜单id',
    extra     text         null comment '额外不重要信息'
);
```
| id | code | name | sort | parent_id | extra |
|------|------|------|------|----------|-------|
| 1 | home | 首页 | 1 | NULL | some1... |
| 2 | config | 配置 | 1 | 1 | some2... |
| 3 | code | 代码 | 2 | 1 | some3... |

- YAML配置
```yaml
#...
conf:
  - mock_menu:
      rules:
        - ref: $.parent_id -> $.id  # 注意：这里的配置为下面的groupKeys(...)方法提供支持
```

## 示例1：修改或插入数据
去修改`mock_menu`表 code为`home`的记录名称`name`,如果无菜单则插入一条新记录（设置id）
::: code-group
```kotlin [Kotlin]
runUseTable {
    useTable("mock_menu")
        .lookupKeys("code" to "home")
        .columnsWithDefault("id" to uuid())
        .columnsWithForceOverride("name" to "首页")
        .gen()
}
```
```java [Java]
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    run.useTable("mock_menu")
        .lookupKeys(Map.of("code" to "home"))
        .columnsWithDefault(Map.of("id" to run.uuid()))
        .columnsWithForceOverride(Map.of("name" to "新首页"))
        .gen();
});
```
```sql [最终生成的SQL]
-- mock_menu
delete from mock_menu where id = '1';
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('1', '首页', 'home', 1, NULL, 'some...');

```
:::

## 示例2：调整分组下数据
修改第二层菜单为（`config`,`xxx`）,其他第二层菜单删除
> 注意：这里需要上面的YAML配置提供前提分组支持
::: code-group
```kotlin [Kotlin]
// 查询顶层菜单
val topMenu = it.querySql(Env.DEV, "select * from mock_menu where parent_id is null").first()
runUseTable {
    val nowMenuCodeList = listOf("config", "xxx")

    nowMenuCodeList.forEachIndexed { index, code ->
        useTable("mock_menu")
            .groupKeys("parent_id" to topMenu["id"])  // 注意：这里标注分组值
            .lookupKeys("code" to code)
            .columnsWithDefault("id" to uuid())
            .columnsWithForceOverride("sort" to index)
            .gen()
    }
}
```
```java [Java]
// 查询顶层菜单
var topMenu = sqlTemplate.querySql(Env.DEV, "select * from mock_menu where parent_id is null").get(0)
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    var nowMenuCodeList = List.of("config", "xxx")
    
    for (int index = 0; index < nowMenuCodeList.size; index++) {
        var code = nowMenuCodeList.get(index);
        run.useTable("mock_menu")
            .groupKeys("parent_id" to topMenu.get("id"))  // 注意：这里标注分组值
            .lookupKeys("code" to code)
            .columnsWithDefault("id" to run.uuid())
            .columnsWithForceOverride("sort" to i)
            .gen();
    }
});
```
```sql [最终生成的SQL]
-- mock_menu
delete from mock_menu where parent_id = '1';
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('2', '配置', 'config', 0, '1', 'some2...');
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('4df6e11d52fc465e838c36640451b1f3', NULL, 'xxx', 1, '1', NULL);
```
:::


## 示例3：插入多层级数据
增加一层菜单`ext`,以及相应子菜单(`ext1`,`ext2`)

::: code-group
```kotlin [Kotlin]
// 查询顶层菜单
val topMenu = it.querySql(Env.DEV, "select * from mock_menu where parent_id is null").first()
runUseTable {
    useTable("mock_menu")
        .groupKeys("parent_id" to topMenu["id"])
        .lookupKeys("code" to "ext")
        .columnsWithDefault("id" to uuid())
        .columnsWithForceOverride("sort" to 3)
        .gen { parent ->   // gen方法回调支持获取最终生成的数据
            val menuCodeList = listOf("ext1", "ext2")

            menuCodeList.forEachIndexed { index, code ->
                useTable("mock_menu")
                    .groupKeys("parent_id" to parent["id"])  // 这里获取父菜单的id（可能为已有数据的id，也有可能为上面新增数据的uuid()）
                    .lookupKeys("code" to code)
                    .columnsWithDefault("id" to uuid())
                    .columnsWithForceOverride("sort" to index)
                    .gen()
            }
        }
}
```
```java [Java]
// 查询顶层菜单
var topMenu = sqlTemplate.querySql(Env.DEV, "select * from mock_menu where parent_id is null").get(0)
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    run.useTable("mock_menu")
        .groupKeys("parent_id" to topMenu.get("id"))
        .lookupKeys("code" to "ext")
        .columnsWithDefault("id" to uuid())
        .columnsWithForceOverride("sort" to 3)
        .gen { parent ->   // gen方法回调支持获取最终生成的数据
            var menuCodeList = List.of("ext1", "ext2")

            for (int index = 0; index < menuCodeList.size; index++) {
                var code = menuCodeList.get(index);
                run.useTable("mock_menu")
                    .groupKeys("parent_id" to parent.get("id")) // 这里获取父菜单的id（可能为已有数据的id，也有可能为上面新增数据的uuid()）
                    .columnsWithDefault("id" to run.uuid())
                    .columnsWithForceOverride("sort" to i)
                    .gen();
            }
        }
});
```
```sql [最终生成的SQL]
-- mock_menu
delete from mock_menu where parent_id = 'f4c6f71e040e4c80969e0a143c8d7bc0';
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('bebdfc867a214ccba3fd3d9c98e14be2', NULL, 'ext1', 0, 'f4c6f71e040e4c80969e0a143c8d7bc0', NULL);
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('1945601590b742229c5ddc97e27aaea9', NULL, 'ext2', 1, 'f4c6f71e040e4c80969e0a143c8d7bc0', NULL);
-- mock_menu
delete from mock_menu where parent_id = '1';
insert into mock_menu(id, name, code, sort, parent_id, extra) values ('f4c6f71e040e4c80969e0a143c8d7bc0', NULL, 'ext', 3, '1', NULL);
```
:::