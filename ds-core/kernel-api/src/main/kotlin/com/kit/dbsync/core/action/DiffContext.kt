// Created by kitkack on 2026/3/24.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.rule.impl.UpdateStatementMode
import com.kit.dbsync.core.config.rule.supplier.EmptyTableRuleSupplier
import com.kit.dbsync.core.config.rule.supplier.TableRuleSupplier
import com.kit.dbsync.core.model.TableRow

class DiffContext {
    /**
     * 默认update语句处理方式，如果存在UpdateRule则优先取UpdateRule
     */
    var defaultUpdateStatementMode: UpdateStatementMode = UpdateStatementMode.UPDATE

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

    /**
     * genMap
     */
    var genMap: CustomGenMap? = null


    companion object {
        val DEFAULT = DiffContext()
    }
}