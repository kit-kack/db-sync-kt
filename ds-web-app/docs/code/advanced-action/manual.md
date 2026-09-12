# 手动生成

## 适用场景

需要**手工构造或改造数据**而不是简单比对两个库的差异时使用。入口是 `runUseTable`：

```kotlin
runUseTable(env = Env.DEV, mode = GenerateMode.FULL) {
    // useTable / useQuery ...
}
```

| 参数 | 默认值 | 说明 |
|------|--------|------|
| `env` | `Env.DEV` | 读取现有数据的环境 |
| `mode` | `GenerateMode.FULL` | `FULL`：不比对旧数据，直接按构造结果生成；`DIFF`：与 `env` 中匹配到的旧数据比对后再生成 |

生成的 SQL 会直接写入当前 SQL 存储（由 `useFileSqlStorage` / `useMemorySqlStorage` 决定），方法本身没有返回值：

::: code-group
```kotlin [Kotlin]
it.useFileSqlStorage {
    runUseTable {
        useTable("mock_menu")
            .lookupKeys("code" to "home")
            .columnsWithForceOverride("name" to "首页")
            .gen()
    }
}
```
```java [Java]
UseStorageExtensionKt.useFileSqlStorage(it, null, null, false, action -> {
    action.runUseTable(Env.DEV, GenerateMode.FULL, run -> {
        run.useTable("mock_menu")
            .lookupKeys(Map.of("code", "home"))
            .columnsWithForceOverride(Map.of("name", "首页"))
            .gen();
    });
});
```
:::

> 旧版本的 `chain(tableName)` 收集器与 `output(chain)` 已移除。若只需按 `SqlType` 主动收集单条语句，改用 [`channel(tableName).collect(sqlType)`](./sync#sqlchannel)。

## 便捷函数

`runUseTable` 的作用域内（以及 `useTable`/`useQuery` 回调中）可以直接调用内置的取值函数，用于填充列值：

| 函数 | 说明 |
|------|------|
| `uuid()` | 生成去横线的 UUID 字符串 |
| `snowflake()` | 生成雪花算法 ID（字符串） |
| `now()` | 当前时间（同一次运行内取值固定） |
| `randomRate()` / `randomRate(min, max)` | 生成 `0.0~1.0` 或指定区间（左闭右开）的随机利率 |
| `randomDecimal()` / `randomDecimal(max)` / `randomDecimal(min, max)` | 生成随机金额（整数） |
| `randomBigDecimal(scale)` / `randomBigDecimal(min, max, scale)` | 生成指定小数位数的随机金额 |
| `randomDate()` | 生成 2000-01-01 ~ 2030-12-31 之间的随机日期 |

## runUseTable

> 为 `useTable` 和 `useQuery` 方法提供运行环境，手动提供数据生成 SQL

### useTable vs useQuery

`runUseTable` 提供两种操作表数据的方式：

| 方法 | 用途 | 数据来源 | 输出方法 |
|------|------|----------|----------|
| `useTable` | 手动构造或修改表数据 | 代码中手动指定列值 | `gen()` |
| `useQuery` | 从数据库查询并导出数据 | 数据库查询结果 | `export()` |

- `useTable`: 适用于需要手动指定数据内容，或根据条件插入/更新数据的场景
- `useQuery`: 适用于需要从数据库查询现有数据并导出的场景

### 两个关键约定

**`lookupKeys` 与 `groupKeys` 的区别**：`lookupKeys` 在数据库中匹配**同一行**（匹配到多行会报错），匹配到的旧数据会作为基础行，再用 `columnsWithForceOverride` / `columnsWithDefault` 覆盖；`groupKeys` 标记**一组数据**的范围，组内数据参与差异判断依据。

**`gen()` / `export()` 只能调用一次**：同一个 `useTable(...)`（或 `useQuery(...)`）链上重复调用会报 `只能调用一次xxx方法`。

### 列覆盖语义

| 方法 | 语义 |
|------|------|
| `columnsWithForceOverride(...)` | 无条件覆盖该列取值 |
| `columnsWithDefault(...)` | 仅当该列**没有值**时才填充 |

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
        .columnsWithForceOverride(Map.of("name", "首页"))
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
        .gen(parent -> {   // gen方法回调支持获取最终生成的数据
            var menuCodeList = List.of("ext1", "ext2");

            for (int index = 0; index < menuCodeList.size(); index++) {
                var code = menuCodeList.get(index);
                run.useTable("mock_menu")
                    .groupKeys(Map.of("parent_id", parent.get("id"))) // 这里获取父菜单的id（可能为已有数据的id，也有可能为上面新增数据的uuid()）
                    .columnsWithDefault(Map.of("id", run.uuid()))
                    .columnsWithForceOverride(Map.of("sort", index))
                    .gen();
            }
        });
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
