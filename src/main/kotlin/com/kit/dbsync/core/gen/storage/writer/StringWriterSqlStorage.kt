// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.gen.result.StatementType
import com.kit.dbsync.core.gen.storage.SqlStorage
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.gen.storage.computedFinalScene
import java.io.StringWriter

fun SqlTemplate.useStringStorage(block: ()-> Unit): SqlStorage{
    val storage = StringWriterSqlStorage(this)
    this.configFlyweight.sqlStorage =  storage
    block()
    this.configFlyweight.sqlStorage =  null
    return storage
}

class StringWriterSqlStorage(
    sqlTemplate: SqlTemplate
): WriterSqlStorage(false,sqlTemplate) {
    /**
     * 创建输出流
     */
    override fun createWriter(scene: String) = StringWriter()

    /**
     * 获取最终内容
     */
    override fun getFinalContent(
        scene: String?,
        statementType: StatementType?
    ): String? {
        val finalScene = computedFinalScene(scene, statementType)
        val writer = writerPool[finalScene] ?: return null
        return writer.toString()
    }
}