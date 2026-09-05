package com.kit.dbsync.ext.usetable

import com.kit.dbsync.core.model.TableRow
import java.util.function.Consumer

class MockTable internal constructor(tableName: String, runUseTable: RunUseTable) :
    BaseTableOperation(tableName, runUseTable) {

    internal val internalForceUpdateColumns: MutableMap<String, Any?> = mutableMapOf()
    internal val internalOnlyDefaultUpdateColumns: MutableMap<String, Any?> = mutableMapOf()

    /**
     * 用于匹配查找 数据库中的 同一条数据
     */
    fun lookupKeys(vararg lookupKeys: Pair<String, Any?>): MockTable {
        this.internalLookupKeys.putAll(lookupKeys)
        return this
    }

    /**
     * 用于匹配查找 数据库中的 同一条数据
     */
    fun lookupKeys(lookupKeys: Map<String, Any?>): MockTable {
        this.internalLookupKeys.putAll(lookupKeys)
        return this
    }

    /**
     * 用于匹配查找 一组数据
     */
    fun groupKeys(vararg groupKeys: Pair<String, Any?>): MockTable {
        this.internalGroupKeys.putAll(groupKeys)
        return this
    }

    /**
     * 用于匹配查找 一组数据
     */
    fun groupKeys(groupKeys: Map<String, Any?>): MockTable {
        this.internalGroupKeys.putAll(groupKeys)
        return this
    }

    /**
     * 添加列
     */
    fun columnsWithForceOverride(vararg columns: Pair<String, Any?>): MockTable {
        this.internalForceUpdateColumns.putAll(columns)
        return this
    }

    /**
     * 添加列
     */
    fun columnsWithForceOverride(columns: Map<String, Any?>): MockTable {
        this.internalForceUpdateColumns.putAll(columns)
        return this
    }

    /**
     * 添加列,如果列对应不存在值时进行覆盖
     */
    fun columnsWithDefault(vararg columns: Pair<String, Any?>): MockTable {
        this.internalOnlyDefaultUpdateColumns.putAll(columns)
        return this
    }

    /**
     * 添加列,如果列对应不存在值时进行覆盖
     */
    fun columnsWithDefault(columns: Map<String, Any?>): MockTable {
        this.internalOnlyDefaultUpdateColumns.putAll(columns)
        return this
    }


    fun gen() {
        this.submit("gen")
    }


    fun gen(initializer: Consumer<TableRow>) {
        this.submit("gen", initializer)
    }
}