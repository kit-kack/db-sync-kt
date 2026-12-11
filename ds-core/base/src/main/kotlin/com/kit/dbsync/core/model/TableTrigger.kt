package com.kit.dbsync.core.model

import com.kit.dbsync.core.utils.AttrHolder

/**
 * 触发器（表级对象）
 * @param tableName 触发器所属表名
 * @param triggerName 触发器名
 * @param triggerEvent 触发时机与事件描述（各方言原始文本，如 "BEFORE INSERT"、"BEFORE EACH ROW INSERT OR UPDATE"），取不到时为 null
 * @param source 完整定义语句
 */
class TableTrigger(
    val tableName: String,
    val triggerName: String,
    val triggerEvent: String?,
    val source: String,
) {
    val attrs = AttrHolder<TableTrigger>()

    /**
     * 差异判断
     @param ignoreCase 表名、触发器名是否忽略大小写
     */
    fun isDiff(other: TableTrigger, ignoreCase: Boolean = false): Boolean {
        return !tableName.equals(other.tableName, ignoreCase = ignoreCase)
                || !triggerName.equals(other.triggerName, ignoreCase = ignoreCase)
                || diffWith(other).isNotEmpty()
    }

    /**
     * 返回与 [other] 的差异原因列表（"x: 旧 → 新"），为空即无差异；source 按 [normalizeDefinition] 规范化后比较
     */
    fun diffWith(other: TableTrigger): List<String> {
        val changes = mutableListOf<String>()
        if (this.triggerEvent != other.triggerEvent) {
            changes += "event: ${other.triggerEvent} → ${this.triggerEvent}"
        }
        if (normalizeDefinition(this.source) != normalizeDefinition(other.source)) {
            changes += "definition changed"
        }
        if (this.attrs != other.attrs) {
            changes += "attrs changed"
        }
        return changes
    }

    override fun equals(other: Any?): Boolean {
        return other is TableTrigger && !isDiff(other)
    }

    override fun hashCode(): Int {
        var result = tableName.hashCode()
        result = 31 * result + triggerName.hashCode()
        result = 31 * result + (triggerEvent?.hashCode() ?: 0)
        result = 31 * result + source.hashCode()
        result = 31 * result + attrs.hashCode()
        return result
    }

    override fun toString(): String {
        return "TableTrigger($triggerName on $tableName)"
    }
}
