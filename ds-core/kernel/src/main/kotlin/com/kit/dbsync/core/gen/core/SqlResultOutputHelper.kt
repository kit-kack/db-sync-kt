package com.kit.dbsync.core.gen.core

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.SqlGenEvent
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.builder.SqlBuilderCallback

typealias CustomGenMap = Map<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>
typealias CustomGenMutableMap = MutableMap<SqlType<*>, (sqlGenerator: SqlGenerator,Any?) -> String>

internal class SqlResultOutputHelper(private val configFlyweight: ConfigFlyweight) {


    /**
     * 处理输出SQL语句，若存在过滤场景需暂存后置处理
     * @param customGenMap 自定义sql生成器，按[SqlType]匹配优先生效，返回空白字符串则跳过该语句
     */
    internal fun deal(
        lowercaseTableName: String,
        dataList: MutableList<Pair<SqlType<*>, Any?>>,
        callback: SqlBuilderCallback?,
        customGenMap: CustomGenMap
    ) {
        val sqlGenerator = configFlyweight.createSqlGenerator(lowercaseTableName)
        val sqlResultList = mutableListOf<SqlResult>()
        // 直接处理
        dataList.forEach { (sqlType, data) ->
            val customGen = customGenMap[sqlType]
            if (customGen != null) {
                val sql = customGen.invoke(sqlGenerator,data)
                if (sql.isNotBlank()) {
                    val sqlResult = SqlResult(sqlType, sql)
                    sqlResultList.add(sqlResult)
                    configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, sqlResult))
                }
            } else {
                sqlGenerator.unsafeGenSql(sqlType, data, callback)
                    .ifValid {
                        sqlResultList.add(it)
                        configFlyweight.triggerEvent(SqlGenEvent(lowercaseTableName, it))
                    }
            }
        }
        this.writeSqlResult(lowercaseTableName, sqlResultList)
    }

    /**
     * 写入SQL结果
     */
    private fun writeSqlResult(lowercaseTableName: String, sqlResultList: List<SqlResult>) {
        configFlyweight.sqlStorageDeque.forEach {
            it.writeSqlResult(lowercaseTableName, sqlResultList)
        }
    }


}