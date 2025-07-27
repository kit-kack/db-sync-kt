package com.kit.dbsync.dsl.mock

import java.util.*

class MockTable internal constructor(
    internal val tableName: String,
    internal val columns : MutableMap<String, Any?> = mutableMapOf(),
    private val runUseTable: RunUseTable
) {

    val parent: MockTable?
        get() = runUseTable.runStack.lastOrNull()

    fun column(name: String, valueOrElExpression: Any?) : MockTable{
        columns[name] = valueOrElExpression
        return this
    }


    operator fun invoke(block: MockTable.() -> Unit) : MockTable {
        // 拷贝一份
        val newMockTable = MockTable(tableName,columns.toMutableMap(),runUseTable)
        runUseTable.runStack.add(newMockTable)
        block(newMockTable)
        runUseTable.runStack.removeLast()
        runUseTable.data.add(newMockTable)
        return this
    }

    operator fun invoke(vararg columns: Pair<String,Any?>) : MockTable {
        // 拷贝一份
        val newMap = mutableMapOf<String,Any?>()
        newMap.putAll(this@MockTable.columns)
        newMap.putAll(columns)
        val newMockTable = MockTable(tableName,newMap,runUseTable)
        runUseTable.data.add(newMockTable)
        return this
    }

    operator fun invoke(vararg columns: Pair<String,Any?>,block: MockTable.() -> Unit) : MockTable {
        // 拷贝一份
        val newMap = mutableMapOf<String,Any?>()
        newMap.putAll(this@MockTable.columns)
        newMap.putAll(columns)
        val newMockTable = MockTable(tableName,newMap,runUseTable)
        runUseTable.runStack.add(newMockTable)
        block(newMockTable)
        runUseTable.runStack.removeLast()
        runUseTable.data.add(newMockTable)
        return this
    }


    operator fun get(columnName: String): Any? {
        return columns[columnName]
    }

    override fun toString(): String {
        val sj = StringJoiner(",", "$tableName(",")")
        columns.forEach {
            sj.add(it.key + "=" + it.value)
        }
        return sj.toString()
    }
}