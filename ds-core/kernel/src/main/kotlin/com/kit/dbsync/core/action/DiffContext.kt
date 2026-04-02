// Created by kitkack on 2026/3/24.
package com.kit.dbsync.core.action

import com.kit.dbsync.core.config.rule.EmptyTableRuleSupplier
import com.kit.dbsync.core.config.rule.TableRuleSupplier

class DiffContext {
    /**
     * update语句是否转换为delete+insert语句
     */
    var isConvertToInsertForUpdateSt: Boolean = false

    /**
     * 表规则提供者
     */
    var tableRuleSupplier: TableRuleSupplier = EmptyTableRuleSupplier.INSTANCE


    companion object {
        internal val DEFAULT = DiffContext()
    }
}