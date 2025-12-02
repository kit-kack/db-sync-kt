package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.action.AdvancedAction

class ScriptContext(private val advancedAction: AdvancedAction, val attrs: Map<String,Any?> = emptyMap()) : AdvancedAction by advancedAction{
    val sqlTemplate = advancedAction.configFlyweight.sqlTemplate
}
