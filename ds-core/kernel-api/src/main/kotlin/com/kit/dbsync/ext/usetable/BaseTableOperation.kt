package com.kit.dbsync.ext.usetable

import com.kit.dbsync.core.model.TableRow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.function.Consumer

abstract class BaseTableOperation internal constructor(
    internal val tableName: String,
    internal val runUseTable: RunUseTable,
) {
    internal val internalLookupKeys: MutableMap<String, Any?> = mutableMapOf()
    internal val internalGroupKeys: MutableMap<String, Any?> = mutableMapOf()
    internal var internalInitializer: Consumer<TableRow>? = null
    internal val children = mutableListOf<BaseTableOperation>()


    private val submitFlag = AtomicBoolean(false)

    protected fun submit(methodName: String) {
        check(submitFlag.compareAndSet(false, true)) {
            "只能调用一次${methodName}方法"
        }
        runUseTable.tableOperationStack.first().children.add(this)
    }

    protected fun submit(methodName: String, initializer: Consumer<TableRow>) {
        this.submit(methodName)
        this.internalInitializer = { row ->
            runUseTable.tableOperationStack.addFirst(this)
            initializer.accept(row)
            runUseTable.tableOperationStack.removeFirst()
        }
    }
}