package com.kit.dbsync.core.dialect.mysql.cmd

import com.kit.dbsync.core.query.SqlQuery

/**
 * 执行 SHOW CREATE PROCEDURE / TRIGGER，并返回结果集中的 CREATE 语句。
 * 结果列名随版本不同（Create DbProcedure / SQL Original Statement 等），这里按“以 create 开头的那一列”提取。
 * @param objectType PROCEDURE / TRIGGER
 * @param name 对象名
 */
internal fun SqlQuery.queryShowCreate(objectType: String, name: String): String {
    val escaped = "`" + name.replace("`", "``") + "`"
    val row = this.query("SHOW CREATE $objectType $escaped").firstOrNull()
        ?: error("SHOW CREATE $objectType $name 未返回结果")
    return row.values.asSequence()
        .filterIsInstance<String>()
        .firstOrNull { it.trim().startsWith("create", ignoreCase = true) }
        ?.trim()
        ?: error("SHOW CREATE $objectType $name 结果中未找到 CREATE 语句")
}
