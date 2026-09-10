// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import cn.hutool.core.io.FastStringWriter
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.result.StatementType
import java.util.concurrent.atomic.AtomicReference


class MemoryWriterSqlStorage(configFlyweight: ConfigFlyweight, initialCommentBlockFn: InitialCommentBlockFn?) :
    WriterSqlStorage(configFlyweight, initialCommentBlockFn) {
    /**
     * 是否拆分语句类型
     */
    override val isSplitStatementType: Boolean = false

    /**
     * 创建输出流
     */
    override fun createWriter(path: String) = FastStringWriter()


    private val mergedSqlContent = AtomicReference("")

    /**
     * 做合并操作
     */
    override fun doMerged() {
        if(writerPool.isEmpty()){
            return
        }
        val mergedContentWriter = FastStringWriter()
        doWriteFirstCommentInfo(mergedContentWriter)
        for ((_, contentStrWriter) in writerPool.entries) {
            mergedContentWriter.append(contentStrWriter.toString())
        }
        mergedSqlContent.set(mergedContentWriter.toString())
    }

    /**
     * 获取最终内容
     */
    override fun doGetMergedContent(statementType: StatementType): String? {
        return mergedSqlContent.get()
    }
}