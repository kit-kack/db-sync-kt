package com.kit.dbsync.core.config.plugin

import com.kit.dbsync.core.action.AdvancedAction
import com.kit.dbsync.core.config.rule.TableRuleSupplier


class PluginContext(
    val tableName: String,
    val attrs: Map<String, Any?> = emptyMap(),
    private val advancedAction: AdvancedAction,
) :
    AdvancedAction by advancedAction {
    val sqlTemplate = advancedAction.configFlyweight.sqlTemplate
}

interface Plugin {
    /**
     * 表规则覆盖
     */
    val ruleSupplier: TableRuleSupplier?

}