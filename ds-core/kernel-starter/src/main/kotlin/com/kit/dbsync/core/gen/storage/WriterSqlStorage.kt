// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.MetaProperty
import com.kit.dbsync.core.gen.structure.StructureExecutionOrder
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.utils.DEFAULT_FORMATTER
import com.kit.dbsync.core.utils.EmbedSpElPayload
import java.io.Writer
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentSkipListMap
import kotlin.io.path.Path

typealias InitialCommentBlockFn = () -> String

@Suppress("unused")
class FileStartContentContext(
    val username: String,
    val ip: String,
    val now: String
)


abstract class WriterSqlStorage(
    protected val configFlyweight: ConfigFlyweight,
    protected val initialCommentBlock: InitialCommentBlockFn?
) : SqlStorage() {
    protected val writerPool = ConcurrentSkipListMap<String, Writer>()

    /**
     * 是否拆分语句类型
     */
    abstract val isSplitStatementType: Boolean


    /**
     * 创建输出流
     */
    abstract fun createWriter(path: String): Writer

    @Volatile
    protected var merged = false
    protected fun merged() {
        if (merged) return
        synchronized(this) {
            if (merged) return
            merged = true
            this.doMerged()
        }
    }

    /**
     * 做合并操作
     */
    protected abstract fun doMerged()

    /**
     * 获取最终内容
     */
    override fun getMergedContent(statementType: StatementType): String? {
        this.merged()
        return doGetMergedContent(statementType)
    }

    /**
     * 获取最终内容
     */
    protected abstract fun doGetMergedContent(statementType: StatementType): String?

    /**
     * 获取输出流，不存在则创建并写入开头内容
     */
    protected open fun doGetWriter(namespace: String, sqlType: SqlType<*>): Writer {
        super.checkNotClosed()
        val path = Path(namespace, sqlType.sqlKey).toString()
        return writerPool.computeIfAbsent(path) { key ->
            val writer = createWriter(key)
            writer
        }
    }


    /**
     * 结束方法
     */
    override fun close() {
        this.writerPool.values.forEach {
            it.close()
        }
        this.merged()
        this.writerPool.clear()
    }

    /**
     * 写入原始文本
     */
    override fun writeRawSql(sqlResult: SqlResult, namespace: String?) {
        val writer = doGetWriter(namespace ?: "@db-sync-public@", sqlResult.sqlType)
        // 保证并发写入安全
        synchronized(writer) {
            writer.append(sqlResult.sql).appendLine()
        }
    }


    private fun obtainContext(): FileStartContentContext {
        return FileStartContentContext(
            System.getProperty("user.username"),
            "127.0.0.1",
            LocalDateTime.now().format(DEFAULT_FORMATTER)
        )
    }

    val fileStartContentExpr: EmbedSpElPayload? by lazy {
        MetaProperty.FILE_START_CONTENT.readValue(configFlyweight.metaConfig)?.let {
            EmbedSpElPayload(it, configFlyweight.expressionParser)
        }
    }

    /**
     * 默认的写入文件开始信息
     */
    protected fun doWriteFirstCommentInfo(writer: Writer) {
        if (initialCommentBlock == null) {
            // 读取meta配置
            if (fileStartContentExpr != null) {
                writer.appendLine(fileStartContentExpr!!.resolve(obtainContext()))
            } else {
                writer.appendLine("-- Generated at ${LocalDateTime.now().format(DEFAULT_FORMATTER)}")
            }
        } else {
            writer.appendLine(initialCommentBlock())
        }
    }


    /**
     * namespace 的输出顺序：有结构执行顺序时按 (阶段, 拓扑序, 名称)，否则保持字典序
     */
    protected fun namespaceComparator(): Comparator<String> {
        return StructureExecutionOrder.comparatorFor(configFlyweight)
    }

    /**
     * 写入 namespace 的分组注释：@ 开头的对象命名空间用固定中文标题且不查库，表命名空间沿用表注释
     */
    protected fun doWriteNamespaceCommentInfo(writer: Writer, namespace: String) {
        if (namespace.startsWith("@")) {
            writer.append("-- ").appendLine(
                StructureExecutionOrder.NAMESPACE_TITLE[namespace] ?: namespace
            )
            return
        }
        doWriteTableCommentInfo(writer, namespace)
    }

    /**
     * 默认的写入表备注信息
     */
    protected fun doWriteTableCommentInfo(writer: Writer, tableName: String) {
        writer.append("-- ").append(tableName)
        val tableRef = configFlyweight.sqlTemplate.viewTable(Env.DEV, tableName)
        if (tableRef != null && !tableRef.tableComment.isNullOrBlank()) {
            writer.append(": ").append(tableRef.tableComment)
        }
        writer.appendLine()
    }

}