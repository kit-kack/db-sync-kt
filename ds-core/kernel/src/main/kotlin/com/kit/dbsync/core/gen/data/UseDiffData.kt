// Created by kitkack on 2026/7/4.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.action.DiffContext
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.core.CustomGenMutableMap
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.*
import java.util.concurrent.CompletableFuture


/**
 * 编程式API：基于自定义查询对单表数据进行差异覆盖
 *
 * 按[query]设定的查询语句分别查询dev/test两个环境的数据，
 * 依据逻辑主键逐行对比差异，生成delete/update/insert增量SQL并写入当前SQL存储。
 *
 * ```kotlin
 * DbKits.execute("local") {
 *     it.useFileSqlStorage {
 *         useDiffData("comm_text_resource")
 *             .query {
 *                 start() + "select * from [[comm_text_resource]] where effective = true"
 *             }
 *             .keys("item_code")
 *             .pass { it["item_code"] == "mock" }
 *             .ignore("update_time")
 *             .gen(SqlType.BATCH_DELETE) { "" }
 *             .done()
 *     }
 * }
 * ```
 *
 * 显式设置与表规则（通过[rule]注册或YAML中配置的规则）的优先级：
 * - 逻辑主键：[keys] > `PrimaryKeysRule` > 表真实主键
 * - 忽略列：[ignore] 与 `IgnoreRule` 取并集，全局`diff-ignore-columns`配置始终生效
 * - 跳过行：[pass] 或 `PassRule` 任一命中即跳过该行
 * - 分组覆盖：[groupKeys] > `GroupRule`
 */
class UseDiffData(
    private val lowerTableName: String,
    private val advancedAction: AdvancedAction,
    private val tableRuleSupplier: MutableTableRuleSupplier = MutableTableRuleSupplier(
        advancedAction.configFlyweight,
        lowerTableName
    )
) : TableRuleRegistrySupport by tableRuleSupplier {
    private var queryBuilder: SqlLambdaWithEnv? = null
    private val genMap: CustomGenMutableMap = mutableMapOf()
    private val context: DiffContext = DiffContext().also {
        it.tableRuleSupplier = tableRuleSupplier
    }

    /**
     * 设置数据查询语句，dev/test两个环境均使用该语句查询待对比的数据范围
     *
     * 其中`[[表名]]`会按对应环境的schema进行替换，参数通过param提供。
     * 注意：查询结果需包含所有参与对比的列（推荐`select *`），
     * 未查询的列请通过[ignore]排除对比，否则对比时因缺少列值而报错
     */
    fun query(sql: SqlLambdaWithEnv): UseDiffData {
        this.queryBuilder = sql
        return this
    }

    /**
     * 设置行跳过过滤器，返回true的行不参与对比（不生成insert/update/delete）
     */
    fun pass(callback: (row: TableRow) -> Boolean): UseDiffData {
        context.passFilter = callback
        return this
    }

    /**
     * 指定逻辑主键列，未指定时依次取`PrimaryKeysRule`规则、表真实主键
     */
    fun keys(vararg columns: String): UseDiffData {
        this.rule("keys", columns.joinToString(","))
        return this
    }

    /**
     * 指定分组列，任一行数据变动时整个分组的数据全量覆盖（delete分组+insert组内数据）
     */
    fun groupKeys(vararg columns: String): UseDiffData {
        this.rule("group", columns.joinToString(","))
        return this
    }

    /**
     * 指定对比时忽略的列，仅影响差异比较，不影响生成内容
     */
    fun ignore(vararg columns: String): UseDiffData {
        this.rule("ignore", columns.joinToString(","))
        return this
    }

    /**
     * 自定义行比较器，返回true表示两行视为一致（不生成差异语句）；
     * 未设置时按列值逐个比较
     */
    fun compare(callback: (devRow: TableRow, testRow: TableRow) -> Boolean): UseDiffData {
        context.compareFunction = callback
        return this
    }

    /**
     * 自定义指定[sqlType]的SQL生成逻辑，覆盖默认生成器；返回空白字符串则不输出该语句
     */
    fun <T> gen(sqlType: SqlType<LookupKey<T>>, callback: (sqlGenerator: SqlGenerator,data: T) -> String): UseDiffData {
        @Suppress("UNCHECKED_CAST")
        this.genMap[sqlType] = callback as (SqlGenerator,Any?) -> String
        return this
    }

    /**
     * update语句转换为insert语句（配合差异行整行数据重新插入）
     */
    fun convertUpdateToInsert(): UseDiffData {
        context.isConvertToInsertForUpdateSt = true
        return this
    }

    /**
     * 执行差异对比，并将生成的SQL输出至当前SQL存储
     */
    fun done() {
        val queryBuilder = this.queryBuilder
        checkNotNull(queryBuilder) {
            "表${lowerTableName}未通过query(...)设置查询语句，无法进行数据差异对比"
        }
        val configFlyweight = advancedAction.configFlyweight
        val sqlTemplate = configFlyweight.sqlTemplate
        val devTable = sqlTemplate.viewDevTable(lowerTableName)

        // 并行加载dev/test两个环境数据
        val sqlGenerator = configFlyweight.createSqlGenerator(lowerTableName)
        val devDataFuture = CompletableFuture.supplyAsync({ queryData(sqlTemplate, Env.DEV,sqlGenerator, queryBuilder) },configFlyweight.executor)
        val testDataFuture = CompletableFuture.supplyAsync({ queryData(sqlTemplate, Env.TEST,sqlGenerator, queryBuilder) },configFlyweight.executor)
        CompletableFuture.allOf(devDataFuture, testDataFuture).join()
        val chain = internalManualDiffDataOverride(
            configFlyweight,
            devTable,
            devDataFuture.join(),
            testDataFuture.join(),
            this.context
        )
        this.advancedAction.output(chain, this.genMap, null)
    }


    /**
     * 使用[queryBuilder]查询指定环境数据，未得到有效查询上下文时返回空数据
     */
    private fun queryData(sqlTemplate: SqlTemplate, env: Env,sqlGenerator: SqlGenerator, queryBuilder: SqlLambdaWithEnv): List<TableRow> {
        val operation = queryBuilder(SqlOperation(OutputType.QUERY,sqlGenerator), env)
        val sqlContext = resolveContextFromOperation(operation) ?: return emptyList()
        return sqlTemplate.querySqlWithTable(env, lowerTableName, sqlContext)
    }
}
