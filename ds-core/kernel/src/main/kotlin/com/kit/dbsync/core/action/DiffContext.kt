// Created by kitkack on 2026/3/24.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.rule.EmptyTableRuleSupplier
import com.kit.dbsync.core.config.rule.TableRuleSupplier
import com.kit.dbsync.core.model.TableRow

class DiffContext {
    /**
     * update语句是否转换为delete+insert语句
     */
    var isConvertToInsertForUpdateSt: Boolean = false

    /**
     * 表规则提供者
     */
    var tableRuleSupplier: TableRuleSupplier = EmptyTableRuleSupplier.INSTANCE

    /**
     *  pass过滤
     */
    var passFilter: ((TableRow) -> Boolean)? = null

    /**
     * 比较判断
     */
    var compareFunction: ((devRow: TableRow, testRow: TableRow) -> Boolean)? = null


    companion object {
        internal val DEFAULT = DiffContext()
    }
}