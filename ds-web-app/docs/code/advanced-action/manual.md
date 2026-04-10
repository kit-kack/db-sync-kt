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

> 为`useTable`和`useQuery`方法提供运行环境，手动提供数据生成SQL

### useTable vs useQuery

`runUseTable` 提供两种操作表数据的方式：

| 方法 | 用途 | 数据来源 | 输出方法 |
|------|------|----------|----------|
| `useTable` | 手动构造或修改表数据 | 代码中手动指定列值 | `gen()` |
| `useQuery` | 从数据库查询并导出数据 | 数据库查询结果 | `export()` |

- `useTable`: 适用于需要手动指定数据内容，或根据条件插入/更新数据的场景
- `useQuery`: 适用于需要从数据库查询现有数据并导出的场景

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
        .lookupKeys(Map.of("code", "home"))
        .columnsWithDefault(Map.of("id", run.uuid()))
        .columnsWithForceOverride(Map.of("name", "新首页"))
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
var topMenu = sqlTemplate.querySql(Env.DEV, "select * from mock_menu where parent_id is null").get(0);
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    var nowMenuCodeList = List.of("config", "xxx");

    for (int index = 0; index < nowMenuCodeList.size(); index++) {
        var code = nowMenuCodeList.get(index);
        run.useTable("mock_menu")
            .groupKeys(Map.of("parent_id", topMenu.get("id")))  // 注意：这里标注分组值
            .lookupKeys(Map.of("code", code))
            .columnsWithDefault(Map.of("id", run.uuid()))
            .columnsWithForceOverride(Map.of("sort", index))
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
var topMenu = sqlTemplate.querySql(Env.DEV, "select * from mock_menu where parent_id is null").get(0);
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    run.useTable("mock_menu")
        .groupKeys(Map.of("parent_id", topMenu.get("id")))
        .lookupKeys(Map.of("code", "ext"))
        .columnsWithDefault(Map.of("id", run.uuid()))
        .columnsWithForceOverride(Map.of("sort", 3))
        .gen { parent ->   // gen方法回调支持获取最终生成的数据
            var menuCodeList = List.of("ext1", "ext2");

            for (int index = 0; index < menuCodeList.size(); index++) {
                var code = menuCodeList.get(index);
                run.useTable("mock_menu")
                    .groupKeys(Map.of("parent_id", parent.get("id"))) // 这里获取父菜单的id（可能为已有数据的id，也有可能为上面新增数据的uuid()）
                    .columnsWithDefault(Map.of("id", run.uuid()))
                    .columnsWithForceOverride(Map.of("sort", index))
                    .gen();
            }
        };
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

## 示例4：使用 useQuery 导出查询数据
查询`mock_menu`表中 parent_id 为 `1` 的所有数据并导出
::: code-group
```kotlin [Kotlin]
runUseTable {
    useQuery("mock_menu")
        .groupKeys("parent_id" to "1")
        .export()
}
```
```java [Java]
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    run.useQuery("mock_menu")
        .groupKeys(Map.of("parent_id", "1"))
        .export();
});
```
```sql [最终生成的SQL]
-- mock_menu
delete from mock_menu where parent_id = '1';
insert into mock_menu(id, code, name, sort, parent_id, extra) values ('2', 'config', '配置', 1, '1', 'some2...');
insert into mock_menu(id, code, name, sort, parent_id, extra) values ('3', 'code', '代码', 2, '1', 'some3...');
```
:::

## 示例5：使用 useQuery 导出并处理子数据
查询 parent_id 为 `1` 的所有菜单，并为每个菜单导出其子菜单
::: code-group
```kotlin [Kotlin]
runUseTable {
    useQuery("mock_menu")
        .groupKeys("parent_id" to "1")
        .export { parent ->
            // 导出每个父菜单下的子菜单
            useQuery("mock_menu")
                .groupKeys("parent_id" to parent["id"])
                .export()
        }
}
```
```java [Java]
action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
    run.useQuery("mock_menu")
        .groupKeys(Map.of("parent_id", "1"))
        .export(parent -> {
            // 导出每个父菜单下的子菜单
            run.useQuery("mock_menu")
                .groupKeys(Map.of("parent_id", parent.get("id")))
                .export();
        });
});
```
```sql [最终生成的SQL]
-- mock_menu
delete from mock_menu where parent_id = '1';
insert into mock_menu(id, code, name, sort, parent_id, extra) values ('2', 'config', '配置', 1, '1', 'some2...');
insert into mock_menu(id, code, name, sort, parent_id, extra) values ('3', 'code', '代码', 2, '1', 'some3...');
-- 因为相应的子菜单不存在，故不生成SQL
```
:::