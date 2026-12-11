// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import cn.hutool.core.io.FastStringWriter
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.result.StatementType
import java.io.Writer
import java.util.*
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
     *
     * 与[FileWriterSqlStorage.doMerged] 保持一致：先写文件开头注释，再按命名空间（表名）聚合，
     * 每张表前只写一次表注释信息，然后追加该表下所有 sqlType 的内容。
     */
    override fun doMerged() {
        if (writerPool.isEmpty()) {
            return
        }
        val mergedContentWriter = FastStringWriter()
        doWriteFirstCommentInfo(mergedContentWriter)
        // writerPool 的 key 形如 "<namespace>/<sqlKey>"，namespace 为表名（或 @db-sync-public@）
        // 按命名空间聚合，同一张表的多个 sqlType 归在同一段内，且保持 writerPool 原有的顺序
        // 与 FileWriterSqlStorage 一致：有结构执行顺序时按 (阶段, 拓扑序, 名称) 输出，否则保持字典序
        val namespaceToWriters = TreeMap<String, MutableList<Writer>>(namespaceComparator())
        for ((writerPath, contentStrWriter) in writerPool.entries) {
            namespaceToWriters
                .getOrPut(resolveWriterNamespace(writerPath)) { mutableListOf() }
                .add(contentStrWriter)
        }
        for ((namespace, writers) in namespaceToWriters) {
            // 命名空间非空时才写表注释，避免产生无意义的 "-- " 行
            if (namespace.isNotBlank()) {
                this.doWriteNamespaceCommentInfo(mergedContentWriter, namespace)
            }
            writers.forEach { mergedContentWriter.append(it.toString()) }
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

/**
 * 从 writer 的 path（`<namespace>/<sqlKey>`）中解析命名空间（表名）。
 * path 由 [`kotlin.io.path.Path`] 拼成，Windows 下分隔符为 `\`，Unix 下为 `/`，这里两者都兼容。
 */
internal fun resolveWriterNamespace(writerPath: String): String {
    val index = writerPath.lastIndexOfAny(charArrayOf('/', '\\'))
    return if (index > 0) writerPath.substring(0, index) else ""
}