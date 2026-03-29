// Created by kitkack on 2026/3/29.
package com.kit.dbsync.core.dialect


enum class DialectConstants(loadFn: () -> Dialect) {
    MYSQL({ MySqlDialect() }),
    POSTGRESQL({ PostgreSqlDialect() }),
    ORACLE({ OracleDialect() }),
    KINGBASE({ KingbaseDialect() });

    val dialect: Dialect by lazy { loadFn() }


    companion object {
        /**
         * 加载Dialect实例
         */
        fun loadDialect(dialect: String): Dialect {
            return try {
                val constants = DialectConstants.valueOf(dialect.uppercase())
                constants.dialect
            } catch (e: Exception) {
                throw RuntimeException("dialect[$dialect]不支持", e)
            }
        }
    }
}