// Created by kitkack on 2026/9/10.
package com.kit.dbsync.core.gen.data.loader

import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.utils.NonRepeatCloseSupport
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 数据加载器
 *
 * 数据对比流程中统一的行数据读取入口：屏蔽“数据在数据库中（游标读取）”与“数据已在内存中（集合读取）”
 * 两种来源的差异，让上层对比逻辑只依赖[fetch]/[count]等统一行为。
 *
 * ### 使用方式
 * [withOrder] / [withFilter] / [withCondition] 均返回**新的加载器实例**，原实例不受影响，因此可以链式组合：
 * ```
 * dataLoader.withOrder(primaryKeys)          // 按主键排序，用于归并比较
 *     .withFilter(groupColumns, row)         // 取出该行所在分组的全部数据
 *     .withCondition("status = 1")           // 在sql层面追加过滤条件
 *     .use { groupDataLoader -> ... }        // use 来自 Closeable，作用域结束后自动释放
 * ```
 *
 * ### 派生加载器与资源释放
 * [withOrder] / [withFilter] / [withCondition] 产出的新实例会被登记到当前实例的[subDataLoaderList]中，
 * 因此**只需关闭最外层的加载器**，其派生出的一整条链条都会随之释放——不必逐个关闭中间实例。
 *
 * ### fetch() 为惰性读取
 * [fetch] 返回的是迭代器，**调用本身通常不产生数据库访问**：默认实现下要迭代到第一行数据时才会打开游标
 * （详见[DefaultDataLoader]）。数据量较小时，读取与排序、过滤都有可能在内存中完成。
 *
 * 典型实现：
 * - [DefaultDataLoader]：从数据库按需读取，大数据量走游标流式读取
 * - [CollectionDataLoader]：数据已在内存中的集合读取
 * - [EmptyDataLoader]：无数据场景的空实现（所有操作均为空操作）
 *
 * @see DefaultDataLoader
 * @see CollectionDataLoader
 * @see EmptyDataLoader
 */
abstract class DataLoader : NonRepeatCloseSupport() {

    /**
     * 由当前加载器派生出的子加载器（[withOrder] / [withFilter] / [withCondition] 的产物）
     *
     * 关闭当前加载器时会级联关闭其中的所有子加载器，用于释放派生过程中打开的游标/连接。
     * 使用写时复制列表，允许派生与关闭并发进行——关闭过程中的遍历不会因新增派生而抛出并发修改异常。
     */
    protected val subDataLoaderList = CopyOnWriteArrayList<DataLoader>()

    /**
     * 按指定列对数据排序，返回新的加载器
     *
     * 排序语义（如升降序、空值位置、是否忽略大小写）由具体实现决定，通常用于按主键排序后做归并对比。
     * 返回的新实例由当前实例托管生命周期（见[subDataLoaderList]）。
     *
     * @param columns 参与排序的列名集合
     * @return 排序后的加载器；具体实现可能返回自身（如空实现、列集合为空时）
     */
    fun withOrder(columns: Collection<String>): DataLoader{
        return doWithOrder(columns).also {
            if(it !== this){
                subDataLoaderList.add(it)
            }
        }
    }

    /**
     * 按指定列对数据排序的具体实现，由子类完成，不负责子加载器登记
     *
     * @param columns 参与排序的列名集合
     * @return 排序后的加载器
     */
    protected abstract fun doWithOrder(columns: Collection<String>): DataLoader

    /**
     * 按指定列的等值条件过滤数据，返回新的加载器
     *
     * 常用于取出一行数据所在分组的全部数据：各行在[columns]上的取值与[row]中对应值相等即命中。
     * 返回的新实例由当前实例托管生命周期（见[subDataLoaderList]）。
     *
     * @param columns 参与匹配的列名集合
     * @param row 提供匹配值的行数据
     * @return 过滤后的加载器；具体实现可能返回自身（如空实现、列集合为空时）
     */
    fun withFilter(columns: Collection<String>, row: Row): DataLoader{
        return doWithFilter(columns,row).also {
            if(it !== this){
                subDataLoaderList.add(it)
            }
        }
    }

    /**
     * 按指定列的等值条件过滤数据的具体实现，由子类完成，不负责子加载器登记
     *
     * @param columns 参与匹配的列名集合
     * @param row 提供匹配值的行数据
     * @return 过滤后的加载器
     */
    protected abstract fun doWithFilter(columns: Collection<String>, row: Row): DataLoader

    /**
     * 在sql层面追加过滤条件，返回新的加载器
     *
     * 条件为原生sql片段（如`status = 1 and deleted = 0`），由具体实现决定拼接位置：
     * [DefaultDataLoader]会追加到查询语句的`where`上，使被过滤的数据不会从数据库读取；
     * 数据已在内存中的加载器无法解析条件，默认直接抛出异常，避免条件被静默忽略。
     *
     * 返回的新实例由当前实例托管生命周期（见[subDataLoaderList]）。
     *
     * @param condition 原生sql过滤条件，条件本身应能在`where`后直接使用
     * @return 追加条件后的加载器；具体实现可能返回自身（如空实现、条件为空白时）
     */
    fun withCondition(condition: String): DataLoader{
        return doWithCondition(condition).also {
            if(it !== this){
                subDataLoaderList.add(it)
            }
        }
    }

    /**
     * 在sql层面追加过滤条件的具体实现，由子类完成，不负责子加载器登记
     *
     * 默认实现直接抛出异常：不具备sql条件能力的加载器不应静默忽略过滤条件，
     * 否则会生成包含被过滤数据的脚本。
     *
     * @param condition 原生sql过滤条件
     * @return 追加条件后的加载器
     */
    protected open fun doWithCondition(condition: String): DataLoader {
        throw UnsupportedOperationException("${this::class.simpleName}不支持在sql层面追加过滤条件: $condition")
    }

    /**
     * 统计当前语句命中的数据行数
     *
     * 用于对比前的数据量判断与进度统计，具体实现通常对结果做缓存，避免重复查询。
     *
     * @return 数据行数
     */
    abstract fun count(): Long

    /**
     * 读取数据行
     *
     * 返回惰性迭代器：**调用时不产生数据库访问**，读取在迭代过程中按需进行，因此适合大数据量场景；
     * 迭代完毕后相关游标/连接会自动释放，若中途放弃迭代，需调用[close]显式释放。
     *
     * @return 数据行迭代器
     */
    abstract fun fetch(): Iterator<TableRow>


    /**
     * 释放当前加载器及其全部派生加载器所占用的资源
     *
     * 执行顺序为先关闭[subDataLoaderList]中的子加载器，再关闭当前加载器自身（调用[doClose]）。
     *
     * 该方法**幂等且线程安全**：重复调用与并发调用都只会真正执行一次释放逻辑，
     * 因此在 `use { ... }` 作用域结束、异常退出等场景下可放心调用。
     */
    override fun close() {
        // 先进行children close
        subDataLoaderList.forEach {
            it.close()
        }
        // 再进行自身close
        super.close()
    }




    /**
     * 关闭加载器自身的资源，由子类按需覆盖（如释放游标、连接）
     *
     * 由[close]在保证“只执行一次”的前提下调用，实现中无需再做幂等处理。
     */
    override fun doClose() {}
}


/**
 * 空数据加载器
 *
 * 用于没有数据需要读取的场景（如查询上下文缺失、某一侧环境无对应数据）：
 * - [withOrder] / [withFilter] / [withCondition] 直接返回自身，不产生新的加载器
 * - [count] 恒为`0`，[fetch] 返回空迭代器
 * - 无需释放任何资源（[doClose] 为空实现）
 */
object EmptyDataLoader : DataLoader(){

    override fun doWithOrder(columns: Collection<String>) = this

    override fun doWithFilter(columns: Collection<String>, row: Row) = this

    override fun doWithCondition(condition: String) = this

    override fun count() = 0L

    override fun fetch() = emptyList<TableRow>().iterator()
}
