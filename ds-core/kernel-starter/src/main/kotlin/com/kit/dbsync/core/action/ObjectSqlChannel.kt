package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.ConfigFlyweightImpl
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.LookupKey

/**
 * schema 对象命名空间专用的 SqlChannel。
 *
 * namespace（@sequence / @view / @function / @procedure / @trigger）在构造时固定，与表级 channel 的行为一致：
 * collect 时按该 namespace 生成语句，并写入当前所有 [com.kit.dbsync.core.gen.storage.SqlStorage]。
 * 与表级 channel 的差别只有两点：生成器以占位 Table 构造（这些命名空间不是真实表），
 * 且语句统一落在固定 namespace 下，因此不需要回调链与分组收集（schema 对象不参与按表分组）。
 */
internal class ObjectSqlChannel(
    private val namespace: String,
    private val configFlyweight: ConfigFlyweightImpl
) : SqlChannel {

    /**
     * 命名空间生成器：这些命名空间不是真实表，只能用占位 Table 构造，并且必须关掉 include-schema
     * （这些 builder 只读取 dialectInstance / style / transformIfIsKeyword / sqlOutputStyle）。
     */
    private val sqlGenerator: SqlGenerator = run {
        val holder = configFlyweight.datasourceHolder.test
        SqlGenerator(
            table = Table(
                schemaName = null,
                tableName = namespace,
                tableComment = null,
                columnList = emptyList(),
                primaryKeys = emptyList(),
                indexList = emptyList(),
                foreignKeyList = emptyList(),
            ),
            dialectInstance = holder.metadataQuery.currentDialectInstance,
            style = holder.style,
            transformIfIsKeyword = holder.transformIfIsKeyword,
            isIncludeSchema = false,
            sqlOutputStyle = configFlyweight.sqlOutputStyle,
            supportBatchInsert = GenerateProperty.SUPPORT_BATCH_INSERT.readBoolValue(configFlyweight.genConfig),
            batchInsertSize = GenerateProperty.BATCH_INSERT_SIZE.readValue(configFlyweight.genConfig) ?: 10,
        )
    }

    override fun <P> collect(sqlType: SqlType<LookupKey<P>>, params: P) {
        doCollect(sqlType, params)
    }

    override fun collect(sqlType: SqlType<Unit>) {
        doCollect(sqlType, null)
    }

    private fun doCollect(sqlType: SqlType<*>, params: Any?) {
        sqlGenerator.unsafeGenSql(sqlType, params).ifValid { result ->
            configFlyweight.sqlStorageDeque.forEach {
                it.writeRawSql(result, namespace)
            }
        }
    }
}
