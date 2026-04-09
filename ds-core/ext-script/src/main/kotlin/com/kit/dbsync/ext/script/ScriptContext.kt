package com.kit.dbsync.ext.script

import com.kit.dbsync.core.action.AdvancedAction

@Suppress("unused")
class ScriptContext(val advancedAction: AdvancedAction, val attrs: Map<String, Any?> = emptyMap()) :
    AdvancedAction by advancedAction {
    val sqlTemplate = advancedAction.configFlyweight.sqlTemplate
}