package com.kit.dbsync.core.model

import com.kit.dbsync.core.utils.AttrHolder

/**
 * 存储过程（schema 级对象）
 * @param name 存储过程名
 * @param source 完整定义语句（各方言通过 SHOW CREATE / pg_get_functiondef / USER_SOURCE 聚合得到的原文）
 * @param comment 备注，数据库不提供时为 null
 */
class DbProcedure(
    val name: String,
    val source: String,
    val comment: String? = null,
) {
    val attrs = AttrHolder<DbProcedure>()


    /**
     * 返回与 [other] 的差异原因列表（"x: 旧 → 新"），为空即无差异；source 按 [normalizeDefinition] 规范化后比较
     */
    fun diffWith(other: DbProcedure): List<String> {
        val changes = mutableListOf<String>()
        if (normalizeDefinition(this.source) != normalizeDefinition(other.source)) {
            changes += "definition changed"
        }
        if (this.comment.orEmpty() != other.comment.orEmpty()) {
            changes += "comment: ${other.comment.orEmpty()} → ${this.comment.orEmpty()}"
        }
        if (this.attrs != other.attrs) {
            changes += "attrs changed"
        }
        return changes
    }

    /**
     * 差异判断（基于 [diffWith]）
     */
    fun isDiff(other: DbProcedure): Boolean {
        return this.name != other.name || diffWith(other).isNotEmpty()
    }

    override fun equals(other: Any?): Boolean {
        return other is DbProcedure && !isDiff(other)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + source.hashCode()
        result = 31 * result + (comment?.hashCode() ?: 0)
        result = 31 * result + attrs.hashCode()
        return result
    }

    override fun toString(): String {
        return "DbProcedure($name)"
    }
}
