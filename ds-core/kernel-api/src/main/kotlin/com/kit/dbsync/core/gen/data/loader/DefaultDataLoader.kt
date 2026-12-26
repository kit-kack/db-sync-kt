// Created by kitkack on 2026/9/10.
package com.kit.dbsync.core.gen.data.loader

import com.alibaba.druid.DbType
import com.alibaba.druid.sql.PagerUtils
import com.alibaba.druid.sql.SQLUtils
import com.alibaba.druid.sql.ast.SQLExprImpl
import com.alibaba.druid.sql.ast.SQLOrderBy
import com.alibaba.druid.sql.ast.expr.SQLBinaryOpExpr
import com.alibaba.druid.sql.ast.expr.SQLBinaryOperator
import com.alibaba.druid.sql.ast.statement.SQLSelect
import com.alibaba.druid.sql.ast.statement.SQLSelectOrderByItem
import com.alibaba.druid.sql.ast.statement.SQLSelectQueryBlock
import com.alibaba.druid.sql.ast.statement.SQLSelectStatement
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.model.LowercaseColumnMapRowMapper
import com.kit.dbsync.core.model.Row
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableRow
import org.springframework.jdbc.core.queryForObject
import java.io.Closeable
import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.util.concurrent.CopyOnWriteArrayList
import javax.sql.DataSource

/**
 * 默认数据加载器
 *
 * 特性：
 * 1. 数据量较大（`count >= [SMALL_DATA_THRESHOLD]`）时，[fetch] 为懒加载实现：调用时不产生任何数据库访问，
 *    迭代到第一行数据时才打开游标，之后按 [DEFAULT_FETCH_SIZE] 分批从游标读取，全量数据不会驻留在内存中
 *    （mysql / oceanbase 使用流式游标，pg/kingbase 使用游标逐批读取）
 * 2. 数据量较小（`count < [SMALL_DATA_THRESHOLD]`）时，整体加载转为[CollectionDataLoader]，
 *    之后的 [withOrder] / [withFilter] / [fetch] 均在内存中完成，不再访问数据库
 * 3. [count] 的结果由懒加载字段缓存，同一加载器只会发起一次统计查询
 * 4. 游标在数据读取完毕时自动释放；迭代中途放弃时可通过 [close] 释放连接
 * 5. [withOrder] / [withFilter] / [withCondition] 均返回新的加载器实例，原实例不受影响
 *
 * @param configFlyweight 配置及数据源持有者
 * @param env 数据来源环境
 * @param table 行数据所属的表结构
 * @param sql 查询语句
 * @param params 语句中的参数值，与语句中`?`占位符按顺序一一对应
 */
class DefaultDataLoader(
    private val configFlyweight: ConfigFlyweight,
    private val env: Env,
    private val table: Table,
    sql: String,
    private val params: List<Any> = emptyList()
) : DataLoader() {

    companion object {
        fun ofTableAllData(env: Env,table: Table,configFlyweight: ConfigFlyweight): DefaultDataLoader{
            return DefaultDataLoader(
                configFlyweight, env,table,
                configFlyweight.sqlTemplate.getQueryTableDataSQL(env, tableName = table.tableName)
            )
        }
    }

    /**
     * 数据库类型，用于语句解析与游标读取参数
     */
    private val dbType = configFlyweight.datasourceHolder.executeWith(env){
        metadataQuery.currentDialectInstance.dbType
    }

    /**
     * Druid 语句解析与输出使用的数据库类型。
     * Druid 1.2.28 没有为 DbType.oceanbase 注册 MySQL 输出访问器，直接使用会把反引号标识符输出为双引号，
     * 而 OceanBase MySQL 兼容模式与 MySQL 语法一致，因此这里按 MySQL 处理。
     */
    private val sqlDbType: DbType
        get() = if (dbType == DbType.oceanbase) DbType.mysql else dbType

    /**
     * 查询语句，去除首尾空白及末尾分号（部分数据库如oracle不允许语句以分号结尾）
     */
    private val sql: String =  sql.trim().removeSuffix(SQL_STATEMENT_TERMINATOR).trim()

    /**
     * 已打开但未读取完毕的游标，用于提前终止迭代时释放资源
     */
    private val openedStreamList = CopyOnWriteArrayList<Closeable>()

    /**
     * 小数据量场景下的内存加载器（懒判定并缓存，null表示数据量较大、仍走数据库流式读取）
     */
    private val memoryLoaderLazy: Lazy<DataLoader?> = lazy { buildMemoryLoader() }

    /**
     * 数据量统计结果（懒加载字段：只会发起一次统计查询，之后复用结果）
     */
    private val countLazy: Lazy<Long> = lazy { countFromDatabase() }

    /**
     * 获取内存加载器，数据量小于[SMALL_DATA_THRESHOLD]时返回对应实例，否则返回null
     */
    private fun resolveMemoryLoader(): DataLoader? {
        return memoryLoaderLazy.value
    }

    /**
     * 数据量小于[SMALL_DATA_THRESHOLD]时整体加载到内存，转为[CollectionDataLoader]
     */
    private fun buildMemoryLoader(): DataLoader? {
        val ct = countLazy.value
        if(ct == 0L){
            return EmptyDataLoader
        }else if (countLazy.value >= SMALL_DATA_THRESHOLD) {
            return null
        }
        return CollectionDataLoader(fetchAllRows())
    }

    /**
     * 读取当前语句的全部数据
     */
    private fun fetchAllRows(): List<TableRow> {
        val iterator = streamFetch()
        val rowList = ArrayList<TableRow>()
        while (iterator.hasNext()) {
            rowList.add(iterator.next())
        }
        return rowList
    }

    /**
     * 追加排序字段，返回新的加载器
     *
     * 追加的字段排序优先级最高，语句原有的排序字段作为次级排序保留；
     * 小数据量场景下排序在内存中完成（见[CollectionDataLoader.withOrder]）
     */
    override fun doWithOrder(columns: Collection<String>): DataLoader {
        val memoryLoader = resolveMemoryLoader()
        if (memoryLoader != null) {
            return memoryLoader.withOrder(columns)
        }
        val orderColumns = columns.map { it.trim() }.filter { it.isNotEmpty() }
        if (orderColumns.isEmpty()) {
            return this
        }
        return DefaultDataLoader(configFlyweight, env, table, appendOrderBy(sql, orderColumns), params)
    }

    /**
     * 按指定列对行数据进行等值过滤，返回新的加载器
     *
     * 常用于取出某一行数据所在分组的全部数据：过滤条件为[columns]中每一列与[row]中对应值相等，
     * 行中值为null（或行中不存在该列）时使用`is null`；
     * 过滤值以参数绑定方式传入，避免拼接字面量带来的转义与类型问题；
     * 小数据量场景下过滤在内存中完成（见[CollectionDataLoader.doWithFilter]）
     */
    override fun doWithFilter(columns: Collection<String>, row: Row): DataLoader {
        val memoryLoader = resolveMemoryLoader()
        if (memoryLoader != null) {
            return memoryLoader.withFilter(columns, row)
        }
        if (columns.isEmpty()) {
            return this
        }
        val transformColumn = configFlyweight.datasourceHolder.executeWith(env) { transformIfIsKeyword }
        val filterParams = mutableListOf<Any>()
        val condition = columns.joinToString(FILTER_CONDITION_SEPARATOR) { columnName ->
            val lowerColumnName = columnName.lowercase()
            // 使用表中的原始列名(如pg的混合大小写列)，为sql关键字时自动转义
            val originColumnName = table.lowerColumnNameLookupMap[lowerColumnName] ?: columnName
            val value = row[columnName] ?: row[lowerColumnName]
            if (value == null) {
                "${transformColumn(originColumnName)} is null"
            } else {
                filterParams.add(value)
                "${transformColumn(originColumnName)} = $PARAM_PLACEHOLDER"
            }
        }
        return DefaultDataLoader(
            configFlyweight,
            env,
            table,
            appendCondition(sql, condition),
            params + filterParams
        )
    }

    /**
     * 在查询语句上追加过滤条件，返回新的加载器
     *
     * 条件追加在语句的`where`中（原有条件与新条件都会被括号包裹，避免`or`优先级改变语义），
     * 因此被过滤的数据不会被读取；由于条件在语句层面生效，新实例的[count]与[fetch]都基于过滤后的数据。
     * 数据量较小、已整体加载到内存时同样可用：新实例会重新按追加条件后的语句判定并加载。
     */
    override fun doWithCondition(condition: String): DataLoader {
        if (condition.isBlank()) {
            return this
        }
        return DefaultDataLoader(configFlyweight, env, table, appendCondition(sql, condition), params)
    }


    /**
     * 统计当前语句的数据量
     *
     * 统计结果由懒加载字段[countLazy]持有：无论调用多少次都只会发起一次统计查询，
     * 小数据量判定与整体加载也复用同一份结果
     */
    override fun count(): Long {
        return countLazy.value
    }

    /**
     * 通过数据库统计当前语句的数据量
     */
    private fun countFromDatabase(): Long {
        val countSql = PagerUtils.count(sql, sqlDbType)
        return configFlyweight.datasourceHolder.executeWith(env) {
            namedParameterJdbcTemplate.jdbcOperations
                .queryForObject(countSql, params.toTypedArray()) ?: 0L
        }
    }

    /**
     * 读取数据
     *
     * 数据量小于[SMALL_DATA_THRESHOLD]时返回内存加载器的迭代器（首次访问会触发判定与整体加载）；
     * 否则以数据库游标方式读取，此时调用本身不访问数据库，游标在迭代到第一行数据时才打开
     */
    override fun fetch(): Iterator<TableRow> {
        return resolveMemoryLoader()?.fetch() ?: streamFetch()
    }

    /**
     * 通过数据库游标读取数据
     */
    private fun streamFetch(): Iterator<TableRow> {
        val datasource = configFlyweight.datasourceHolder.executeWith(env) { datasource }
        return StreamRowIterator(
            datasource = datasource,
            sql = sql,
            params = params,
            dbType = dbType,
            tableSupplier = { table },
            openedStreamList = openedStreamList
        )
    }

    /**
     * 释放尚未读取完毕的游标
     */
    override fun doClose() {
        openedStreamList.forEach { stream ->
            closeQuietly { stream.close() }
        }
        openedStreamList.clear()
    }


    /**
     * 追加过滤条件，返回追加后的语句
     *
     * 优先使用语句解析插入，可正确处理`group by`/`order by`/`limit`等子句
     */
    private fun appendCondition(sql: String, condition: String): String {
        return runCatching {
            applyCondition(sql, condition)
        }.getOrElse {
            appendBeforeTailClause(sql, "($condition)")
        }
    }

    /**
     * 通过语句解析追加过滤条件
     *
     * 原有的`where`条件与新条件都会被括号包裹，避免条件中`or`的优先级导致语义变化
     */
    private fun applyCondition(sql: String, condition: String): String {
        val select = resolveSelect(sql, CONDITION_OPERATION)
        val queryBlock = resolveQueryBlock(select, sql, CONDITION_OPERATION)
        val conditionExpr = SQLUtils.toSQLExpr(condition, sqlDbType)
        val whereExpr = queryBlock.where
        if (whereExpr == null) {
            queryBlock.where = conditionExpr
        } else {
            (whereExpr as? SQLExprImpl)?.setParenthesized(true)
            (conditionExpr as? SQLExprImpl)?.setParenthesized(true)
            queryBlock.where = SQLBinaryOpExpr(whereExpr, SQLBinaryOperator.BooleanAnd, conditionExpr, sqlDbType)
        }
        return SQLUtils.toSQLString(select, sqlDbType)
    }

    /**
     * 将条件插入到`group by`/`order by`/`limit`等子句之前
     */
    private fun appendBeforeTailClause(sql: String, condition: String): String {
        val keyword = if (WHERE_REGEX.containsMatchIn(sql)) "and" else "where"
        val tailClause = TAIL_CLAUSE_REGEX.find(sql)
            ?: return "$sql $keyword $condition"
        return "${sql.take(tailClause.range.first).trimEnd()} $keyword $condition ${sql.drop(tailClause.range.first)}"
    }

    /**
     * 追加排序字段
     *
     * 优先使用语句解析追加，无法解析时退化为语句末尾追加
     */
    private fun appendOrderBy(sql: String, orderColumns: List<String>): String {
        return runCatching {
            applyOrderBy(sql, orderColumns)
        }.getOrElse {
            appendOrderByByText(sql, orderColumns)
        }
    }

    /**
     * 通过语句解析追加排序字段
     */
    private fun applyOrderBy(sql: String, orderColumns: List<String>): String {
        val select = resolveSelect(sql, ORDER_OPERATION)
        val queryBlock = resolveQueryBlock(select, sql, ORDER_OPERATION)
        // 追加的排序字段优先，原有的排序字段去重后作为次级排序保留
        val orderByItemMap = LinkedHashMap<String, SQLSelectOrderByItem>()
        orderColumns.forEach { column ->
            orderByItemMap[orderKey(column)] = SQLUtils.toOrderByItem(column, sqlDbType)
        }
        queryBlock.orderBy?.items?.forEach { item ->
            orderByItemMap.putIfAbsent(orderKey(item.toString()), item)
        }
        queryBlock.orderBy = SQLOrderBy().apply {
            orderByItemMap.values.forEach { addItem(it) }
        }
        return SQLUtils.toSQLString(select, sqlDbType)
    }

    /**
     * 无法解析语句时直接在末尾追加排序（语句已存在排序等子句时无法安全追加）
     */
    private fun appendOrderByByText(sql: String, orderColumns: List<String>): String {
        check(!TAIL_CLAUSE_REGEX.containsMatchIn(sql)) {
            "查询语句已存在排序/分组等子句，无法追加排序字段: $sql"
        }
        return "$sql order by ${orderColumns.joinToString(", ")}"
    }

    /**
     * 解析语句中的查询体
     */
    private fun resolveSelect(sql: String, operation: String): SQLSelect {
        return when (val statement = SQLUtils.parseSingleStatement(sql, sqlDbType)) {
            is SQLSelectStatement -> statement.select
            is SQLSelect -> statement
            else -> error("仅支持对查询语句$operation: $sql")
        }
    }

    /**
     * 解析语句中的查询块（不支持union等联合查询）
     */
    private fun resolveQueryBlock(select: SQLSelect, sql: String, operation: String): SQLSelectQueryBlock {
        return select.query as? SQLSelectQueryBlock
            ?: error("仅支持对普通查询语句$operation(不支持union等): $sql")
    }

    /**
     * 排序字段去重key（忽略排序方向）
     */
    private fun orderKey(orderText: String): String {
        return ORDER_TEXT_SEPARATOR_REGEX.split(orderText.trim()).first().lowercase()
    }
}


/**
 * 默认游标批量读取数量
 */
private const val DEFAULT_FETCH_SIZE = 500

/**
 * 小数据量阈值：数据量小于该值时整体加载到内存（[CollectionDataLoader]），避免反复查询数据库
 */
private const val SMALL_DATA_THRESHOLD = 5000L

/**
 * 语句结束符
 */
private const val SQL_STATEMENT_TERMINATOR = ";"

/**
 * 过滤条件连接符（多列过滤时使用and连接）
 */
private const val FILTER_CONDITION_SEPARATOR = " and "

/**
 * jdbc参数占位符
 */
private const val PARAM_PLACEHOLDER = "?"

/**
 * 追加过滤条件时的操作描述（用于错误提示）
 */
private const val CONDITION_OPERATION = "追加过滤条件"

/**
 * 追加排序时的操作描述（用于错误提示）
 */
private const val ORDER_OPERATION = "设置排序"



/**
 * 语句尾部的子句（追加条件时需要插入到这些子句之前）
 */
private val TAIL_CLAUSE_REGEX =
    Regex("\\s(group\\s+by|having|order\\s+by|limit|offset|union|for\\s+update)\\b", RegexOption.IGNORE_CASE)

private val WHERE_REGEX = Regex("\\bwhere\\b", RegexOption.IGNORE_CASE)
private val ORDER_TEXT_SEPARATOR_REGEX = Regex("\\s+")


/**
 * 基于jdbc游标的行迭代器
 *
 * 游标在首次读取时打开，逐行读取且不在内存中缓存行数据；
 * 数据读取完毕自动释放连接，未读取完毕时可调用[close]主动释放
 */
private class StreamRowIterator(
    private val datasource: DataSource,
    private val sql: String,
    private val params: List<Any?>,
    private val dbType: DbType,
    private val tableSupplier: () -> Table,
    private val openedStreamList: MutableList<Closeable>
) : Iterator<TableRow>, Closeable {

    private var connection: Connection? = null

    private var statement: PreparedStatement? = null

    private var resultSet: ResultSet? = null

    /**
     * 已预取但未被消费的行
     */
    private var nextRow: TableRow? = null

    private var readRowCount = 0

    private var closed = false

    override fun hasNext(): Boolean {
        if (nextRow != null) {
            return true
        }
        if (closed) {
            return false
        }
        openIfNeeded()
        val resultSet = requireNotNull(this.resultSet)
        if (!resultSet.next()) {
            close()
            return false
        }
        readRowCount++
        nextRow = mapToTableRow(resultSet)
        return true
    }

    override fun next(): TableRow {
        if (!hasNext()) {
            throw NoSuchElementException("数据已全部读取完毕")
        }
        return requireNotNull(nextRow).also { nextRow = null }
    }

    override fun close() {
        if (closed) {
            return
        }
        closed = true
        nextRow = null
        openedStreamList.remove(this)
        val connection = this.connection
        val statement = this.statement
        val resultSet = this.resultSet
        this.connection = null
        this.statement = null
        this.resultSet = null
        closeQuietly { resultSet?.close() }
        closeQuietly { statement?.close() }
        if (connection != null) {
            closeQuietly {
                if (!connection.isClosed) {
                    if (!connection.autoCommit) {
                        connection.rollback()
                    }
                    connection.close()
                }
            }
        }
    }

    /**
     * 首次读取时打开游标
     */
    private fun openIfNeeded() {
        if (connection != null) {
            return
        }
        val connection = datasource.connection
        try {
            // pg/kingbase 驱动只有在非自动提交模式下才会使用游标逐批读取
            if (dbType == DbType.postgresql || dbType == DbType.kingbase) {
                connection.autoCommit = false
            }
            val statement = connection.prepareStatement(sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)
            statement.fetchSize = resolveFetchSize(dbType)
            params.forEachIndexed { index, param ->
                statement.setObject(index + 1, param)
            }
            this.connection = connection
            this.statement = statement
            this.resultSet = statement.executeQuery()
            openedStreamList.add(this)
        } catch (e: Exception) {
            // 打开失败时立即释放已创建的连接
            closeQuietly { connection.close() }
            throw e
        }
    }

    private fun mapToTableRow(resultSet: ResultSet): TableRow {
        val columnMap = LowercaseColumnMapRowMapper.INSTANCE.mapRow(resultSet, readRowCount)
        val tableRow = TableRow(tableSupplier())
        columnMap.forEach { (columnName, value) ->
            if (columnName != null) {
                tableRow[columnName] = value
            }
        }
        return tableRow
    }
}


/**
 * mysql / oceanbase（MySQL 模式）驱动只有将 fetchSize 设置为[Int.MIN_VALUE]才会真正流式读取，其余数据库使用正数批量大小
 */
private fun resolveFetchSize(dbType: DbType): Int {
    return if (dbType == DbType.mysql || dbType == DbType.oceanbase) Int.MIN_VALUE else DEFAULT_FETCH_SIZE
}


private inline fun closeQuietly(block: () -> Unit) {
    try {
        block()
    } catch (_: Exception) {
        // 释放资源时的异常直接忽略
    }
}
