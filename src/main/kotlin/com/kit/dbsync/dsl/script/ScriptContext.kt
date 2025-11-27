package com.kit.dbsync.dsl.script

import com.kit.dbsync.core.action.AdvancedAction

class ScriptContext(private val advancedAction: AdvancedAction) : AdvancedAction by advancedAction{
    val sqlTemplate = advancedAction.configFlyweight.sqlTemplate
}
