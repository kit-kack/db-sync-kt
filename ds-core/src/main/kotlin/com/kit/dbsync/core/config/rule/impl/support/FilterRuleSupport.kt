package com.kit.dbsync.core.config.rule.impl.support

import com.kit.dbsync.core.config.rule.RuleContext
import com.kit.dbsync.core.config.rule.impl.FilterRule
import com.kit.dbsync.core.utils.Lookup
import com.kit.dbsync.core.utils.traverseAllIncomingVertex


/**
 * 表是否支持过滤
 */
val RULE_CONTEXT_SUPPORT_FILTER_TABLE_SET = Lookup<RuleContext, MutableSet<String>>("RULE_CONTEXT_TABLE_NODE_STATUS")




/**
 * 获取支持过滤的表集合
 */
internal fun initSupportFilterTableSet(context: RuleContext){
    val supportFilterTableSet = context.attrs.computeIfAbsent(RULE_CONTEXT_SUPPORT_FILTER_TABLE_SET){
        mutableSetOf()
    }
    @Suppress("UNCHECKED_CAST")
    val filterRules = context.globalTableRules.values.flatten().filter { it is FilterRule } as List<FilterRule>
    val graph = context.attrs.get(RULE_CONTEXT_LOWER_DEPEND_TABLE_GRAPH)

    filterRules.forEach { rule ->
        supportFilterTableSet.add(rule.lowerTableName)
        // 下游节点同样支持后续过滤
        graph?.traverseAllIncomingVertex(rule.lowerTableName){ prev, _ ->
            supportFilterTableSet.add(prev)
        }
    }

}


