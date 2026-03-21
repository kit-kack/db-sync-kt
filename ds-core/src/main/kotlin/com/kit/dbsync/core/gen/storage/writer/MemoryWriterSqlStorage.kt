// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.result.StatementType
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import java.io.StringWriter


class MemoryWriterSqlStorage(configFlyweight: ConfigFlyweight, initialCommentBlockFn: InitialCommentBlockFn?) :
    WriterSqlStorage(configFlyweight, initialCommentBlockFn) {
    /**
     * 是否拆分语句类型
     */
    override val isSplitStatementType: Boolean = false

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