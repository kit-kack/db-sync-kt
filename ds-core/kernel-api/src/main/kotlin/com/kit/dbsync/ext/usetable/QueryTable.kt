package com.kit.dbsync.ext.usetable

import com.kit.dbsync.core.model.TableRow
import java.util.function.Consumer

class QueryTable internal constructor(
    tableName: String, runUseTable: RunUseTable,
) : BaseTableOperation(tableName, runUseTable) {

    /**
     * 用于匹配查找 数据库中的 同一条数据
     */
    fun lookupKeys(vararg lookupKeys: Pair<String, Any?>): QueryTable {
        this.internalLookupKeys.putAll(lookupKeys)
        return this
    }

    /**
     * 用于匹配查找 数据库中的 同一条数据
     */
    fun lookupKeys(lookupKeys: Map<String, Any?>): QueryTable {
        this.internalLookupKeys.putAll(lookupKeys)
        return this
    }

    /**
     * 用于匹配查找 一组数据
     */
    fun groupKeys(vararg groupKeys: Pair<String, Any?>): QueryTable {
        this.internalGroupKeys.putAll(groupKeys)
        return this
    }

    /**
     * 用于匹配查找 一组数据
     */
    fun groupKeys(groupKeys: Map<String, Any?>): QueryTable {
        this.internalGroupKeys.putAll(groupKeys)
        return this
    }


    fun export() {
        this.submit("export")
    }


    fun export(initializer: Consumer<TableRow>) {
        this.submit("export", initializer)
    }
}
