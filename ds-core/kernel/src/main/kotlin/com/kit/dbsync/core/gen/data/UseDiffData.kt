// Created by kitkack on 2026/7/4.
package com.kit.dbsync.core.gen.data

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.gen.core.Chain
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey
import com.kit.dbsync.core.utils.Operation
import com.kit.dbsync.core.utils.SqlContext
import com.kit.dbsync.core.utils.SqlOperation
import com.kit.dbsync.core.utils.ifNotEmpty
import com.kit.dbsync.core.utils.resolveContextFromOperation

typealias SqlLambdaWithEnv = SqlOperation.(env: Env) -> Operation

class UseDiffData(
    private val lowerTableName: String,
    private val configFlyweight: ConfigFlyweight,
    private val tableRuleSupplier: MutableTableRuleSupplier = MutableTableRuleSupplier(configFlyweight, lowerTableName)
) : TableRuleRegistrySupport by tableRuleSupplier {
    private val context: DiffContext = DiffContext(tableRuleSupplier)

    fun query(sql: SqlLambdaWithEnv): UseDiffData {
        context.queryBuilder = sql
        return this
    }

    fun pass(callback: (row: TableRow) -> Boolean): UseDiffData {
        context.passFilter = callback
        return this
    }

    fun keys(vararg columns: String): UseDiffData {
        context.primaryKeys = columns.toList()
        return this
    }

    fun groupKeys(vararg columns: String): UseDiffData {
        context.groupKeys = columns.toList()
        return this
    }

    fun ignore(vararg columns: String): UseDiffData {
        context.ignoreColumns = columns.toList()
        return this
    }

    fun compare(callback: (devRow: TableRow, testRow: TableRow) -> Boolean): UseDiffData {
        context.compareFunction = callback
        return this
    }

    fun <T> gen(sqlType: SqlType<LookupKey<T>>, callback: (data: T) -> String): UseDiffData {
        @Suppress("UNCHECKED_CAST")
        context.genMap[sqlType] = callback as (Any?) -> String
        return this
    }

    fun convertUpdateToInsert(): UseDiffData {
        context.isConvertToInsertForUpdateSt = true
        return this
    }

    fun done() {
        val sqlTemplate = configFlyweight.sqlTemplate
//        val devTable = sqlTemplate.viewDevTable(tableName)

//        val devData = queryData(Env.DEV)
//        val testData = queryData(Env.TEST)
//
//        val config = DiffTool.DiffConfig(
//            table = devTable,
//            primaryKeys = primaryKeys.toList(),
//            ignoreColumns = ignoreColumns.toSet(),
//            passFilter = passFilter,
//            compareFunction = compareFunction,
//            groupColumns = groupKeys.toList(),
//            isConvertToInsertForUpdateSt = isConvertToInsertForUpdateSt,
//        )
//
//        val chain = DiffTool(configFlyweight).diff(devData, testData, config)
//        output(chain)
    }


//    private fun output(chain: Chain) {
//        if (chain.toDealDataList.isEmpty()) {
//            return
//        }
//        val lowercaseTableName = tableName.lowercase()
//        val sqlGenerator = createSqlGenerator()
//        val sqlResultList = mutableListOf<SqlResult>()
//
//        chain.toDealDataList.forEach { (sqlType, data) ->
//            val customGen = genMap[sqlType]
//            if (customGen != null) {
//                val sql = customGen.invoke(data)
//                if (sql.isNotBlank()) {
//                    sqlResultList.add(SqlResult(sqlType, sql))
//                }
//            } else {
//                sqlGenerator.unsafeGenSql(sqlType, data, null)
//                    .ifValid { sqlResultList.add(it) }
//            }
//        }
//
//        configFlyweight.sqlStorageDeque.forEach {
//            it.writeSqlResult(lowercaseTableName, sqlResultList)
//        }
//    }
//
//    private fun createSqlGenerator(): SqlGenerator {
//        val holder = configFlyweight.datasourceHolder.test
//        val isIncludeSchema = GenerateProperty.INCLUDE_SCHEMA.readBoolValue(configFlyweight.genConfig)
//        return SqlGenerator(
//            table = configFlyweight.sqlTemplate.viewDevTable(tableName),
//            dialectInstance = holder.metadataQuery.currentDialectInstance,
//            style = holder.style,
//            transformIfIsKeyword = holder.transformIfIsKeyword,
//            isIncludeSchema = isIncludeSchema,
//            sqlOutputStyle = configFlyweight.sqlOutputStyle
//        )
//    }
}

fun main(useDiffData: UseDiffData) {
    useDiffData
        .query {
            start() + "select * from [[comm_text_resource]] where item_code in (" + param(
                arrayOf("123")
            ) + ") and effective = true"
        }
        .keys("dfdfd", "dfdfd")
        .pass {
            it["item_code"] == "mock"
        }
        .ignore("1212", "1231231")
        .gen(SqlType.BATCH_INSERT) { data ->
            "dfdf"
        }
        .gen(SqlType.BATCH_DELETE) { data ->
            ""
        }
        .done()

    useDiffData
        .query {
            start() + "select * from [[comm_text_resource]] where item_code in (" + param(
                arrayOf("123")
            ) + ") and effective = true"
        }
        .keys("dfdfd", "dfdfd")
        .pass {
            it["item_code"] == "mock"
        }
        .ignore("1212", "1231231")
        .gen(SqlType.BATCH_INSERT) { data ->
            "dfdf"
        }
        .gen(SqlType.BATCH_DELETE) { data ->
            ""
        }
        .done()
}
