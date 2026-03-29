package com.kit.dbsync.core.model

import com.kit.dbsync.core.dialect.DialectConstants

class IndexType(
    val keyword: String,
    val isKeyword: Boolean = false,
    val supportDialect: List<DialectConstants> = emptyList()
) {

    companion object {
        /**
         * 主键索引
         */
        val PRIMARY = IndexType("PRIMARY")

        /**
         * 唯一索引
         */
        val UNIQUE = IndexType("UNIQUE", true)


        /**
         * 普通索引
         */
        val NORMAL = IndexType("NORMAL")

        /**
         * Hash索引
         */
        val HASH = IndexType("HASH", supportDialect = listOf(DialectConstants.MYSQL, DialectConstants.POSTGRESQL))
    }
}