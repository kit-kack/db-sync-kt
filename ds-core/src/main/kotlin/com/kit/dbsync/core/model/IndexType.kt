package com.kit.dbsync.core.model

class IndexType(val keyword: String,val isKeyword: Boolean = false,val supportDialect: List<String> = emptyList()) {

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
         * MySQL全文索引
         */
        val MYSQL_FULLTEXT = IndexType("FULLTEXT",true, supportDialect = listOf("mysql"))

        /**
         * MySQL空间索引
         */
        val MYSQL_SPATIAL = IndexType("SPATIAL",true,supportDialect = listOf("mysql"))

        /**
         * Hash索引
         */
        val HASH = IndexType("HASH", supportDialect = listOf("mysql","postgresql"))
    }
}
