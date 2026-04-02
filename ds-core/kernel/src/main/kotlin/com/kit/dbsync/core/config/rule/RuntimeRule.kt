package com.kit.dbsync.core.config.rule


/**
 * 运行时规则
 */
data class RuntimeRule(val tableName: String, val ruleName: String, val param: String)