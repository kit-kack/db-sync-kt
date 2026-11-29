# DataLoader

`DataLoader` 是本次数据对比的**行数据来源抽象**：它把「数据在数据库里，需要游标流式读取」和「数据已经在内存里」两种来源统一成同一个接口，让上层的差异比较逻辑只依赖 `fetch()` / `count()`。

包路径：`com.kit.dbsync.core.gen.data.loader`

## 三个实现

| 实现 | 适用场景 | 特点 |
|------|----------|------|
| `DefaultDataLoader` | 从数据库读取 | 数据量小于阈值时整体加载到内存，否则走游标流式读取 |
| `CollectionDataLoader` | 数据已在内存中（手工构造、查询结果） | 直接在集合上排序/过滤，不访问数据库 |
| `EmptyDataLoader` | 某一侧没有数据 | 单例对象，`count()` 恒为 `0`，所有操作都是空操作 |

## 核心方法

| 方法 | 说明 |
|------|------|
| `count()` | 统计命中的数据行数，用于对比前的数据量判断；具体实现会缓存结果 |
| `fetch()` | 返回行数据迭代器，**惰性读取**：调用本身不访问数据库，迭代到第一行时才打开游标 |
| `withOrder(columns)` | 按指定列排序，返回**新的加载器**，原实例不受影响 |
| `withFilter(columns, row)` | 按指定列做等值过滤，返回**新的加载器**；常用于取出某一行所在分组的全部数据 |
| `close()` | 释放当前加载器及其派生加载器占用的资源，幂等且线程安全 |

### 链式使用与生命周期

`withOrder` / `withFilter` 返回的新实例会挂到原实例的 `subDataLoaderList` 上，因此**只需要关闭最外层加载器**，派生出的一整条链条都会随之释放（`Closeable.use { }` 会自动调用）：

```kotlin
dataLoader
    .withOrder(primaryKeys)                   // 按主键排序，用于归并比较
    .withFilter(groupColumns, row)            // 取出该行所在分组的全部数据
    .use { groupDataLoader ->
        groupDataLoader.fetch().forEach { groupRow ->
            // ...
        }
    }
```

::: tip 记得关闭
大数据量场景下游标是**惰性打开**的，如果迭代中途放弃，必须调用 `close()` 释放连接，否则连接会一直被占用。迭代自然结束时游标会自动释放。
:::

## DefaultDataLoader

从数据库按需读取，是最常用的实现。

```kotlin
// 读取整张表
val loader = DefaultDataLoader.ofTableAllData(Env.DEV, devTable, configFlyweight)

// 自定义查询语句（params 与 ? 占位符按顺序一一对应）
val loader2 = DefaultDataLoader(
    configFlyweight,
    Env.TEST,
    table,
    "select * from sys_user where status = ?",
    listOf(1)
)
```

行为要点：

- **小数据量转内存**：`count()` 小于阈值（5000 行）时，数据会一次性加载并转成 `CollectionDataLoader`，之后的排序、过滤、读取都在内存中完成，不再访问数据库；等于 0 时返回 `EmptyDataLoader`
- **`count()` 只查一次**：统计结果被懒加载字段缓存，重复调用不会重复查询，小数据量判定也复用同一份结果
- **大数据量走游标**：数据量达到阈值时使用 JDBC 游标按批读取（MySQL 用流式游标，PostgreSQL / Kingbase 在非自动提交模式下用游标），全量数据不会驻留在内存中
- **`withOrder` / `withFilter` 在数据库侧完成**：大数据量时不是把数据拉到内存再处理，而是改写 SQL——追加的排序字段优先级最高、原有排序作为次级保留；过滤条件以参数绑定方式传入（`null` 值转成 `is null`），并会按表的原始列名处理、对 SQL 关键字自动转义

## CollectionDataLoader

数据已经在内存中时使用，对外行为与 `DefaultDataLoader` 保持一致：

```kotlin
val loader = CollectionDataLoader(devRowList)
val sorted = loader.withOrder(listOf("id"))
```

- `withOrder` / `withFilter` 返回新的加载器实例，原实例不受影响
- 排序稳定，多列排序按顺序依次比较；多次追加排序字段时后追加的优先级更高
- 排序与等值判定分别使用 `ValueCmpHelper` / `ValueEqualsHelper`，与主键归并比较的语义一致
- 二进制列（`byte[]`）按字节内容比较和排序：内容相同即视为相等，不会因为分属不同对象实例而误判差异
- `fetch()` 直接返回集合的迭代器，不拷贝数据

因为差异比较是按逻辑主键归并两侧数据的，手工构造数据时建议自行保证顺序，或先调用 `withOrder(主键列)`。

## EmptyDataLoader

单例对象，用于没有数据需要读取的场景：

- `withOrder` / `withFilter` 直接返回自身，不产生新的加载器
- `count()` 恒为 `0`，`fetch()` 返回空迭代器
- 无需释放任何资源

## 相关 API

`DataLoader` 主要用在下面这些入口上：

- [`AdvancedAction.manualDiffDataOverride`](./sync#manualdiffdataoverride) — 手工提供 dev/test 数据做差异比对
- [`AdvancedAction.diffDataOverride`](./sync#diffdataoverride) — 内部即通过 `DefaultDataLoader.ofTableAllData` 读取两侧数据
- [`useDiffData`](./sync#usediffdata) — 自定义查询的差异覆盖，内部按查询构造 `DefaultDataLoader`
- [手动生成](./manual) — `useTable` / `useQuery` 场景下使用 `CollectionDataLoader` 与 `EmptyDataLoader`
