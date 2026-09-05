// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.property.MetaProperty
import com.kit.dbsync.core.result.SqlResult
import com.kit.dbsync.core.result.StatementType
import com.kit.dbsync.core.utils.DEFAULT_FORMATTER
import com.kit.dbsync.core.utils.EmbedSpElPayload
import java.io.Writer
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap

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
    protected val writerPool = ConcurrentHashMap<String, Writer>()

    /**
     * 是否拆分语句类型
     */
    abstract val isSplitStatementType: Boolean


    /**
     * 计算最终的场景
     */
    protected fun computedFinalScene(scene: String? = null, statementType: StatementType? = null): String {
        val st = if (statementType != null && isSplitStatementType) {
            statementType.name.lowercase()
        } else {
            "common"
        }
        return if (scene != null) {
            "$scene-$st"
        } else {
            st
        }
    }


    /**
     * 创建输出流
     */
    abstract fun createWriter(scene: String): Writer


    /**
     * 获取输出流，不存在则创建并写入开头内容
     */
    private fun computedWriter(scene: String): Writer {
        return writerPool.computeIfAbsent(scene) { key ->
            val writer = createWriter(key)
            this.doWriteFirstCommentInfo(writer)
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
    }


    /**
     * 写入sql结果
     */
    override fun writeSqlResult(
        tableName: String,
        sqlList: List<SqlResult>,
        scene: String?
    ) {
        if (sqlList.isEmpty()) {
            return
        }
        if (!isSplitStatementType) {
            this.doWriteSqlResultDirectly(tableName, scene, null, sqlList)
            return
        }

        val map = sqlList.groupBy {
            it.sqlType.statementType
        }

        map.forEach { (statementType, sqlList) ->
            this.doWriteSqlResultDirectly(tableName, scene, statementType, sqlList)
        }
    }

    /**
     * 写入原始文本
     */
    override fun writeRaw(content: String, scene: String?, statementType: StatementType?) {
        val writer = computedWriter(this.computedFinalScene(scene, statementType))
        // 保证并发写入安全
        synchronized(writer) {
            writer.append(content)
        }
    }


    /**
     * 直接写入sql结果的方法
     */
    private fun doWriteSqlResultDirectly(
        tableName: String,
        scene: String?,
        statementType: StatementType?,
        sqlList: List<SqlResult>
    ) {
        val writer = computedWriter(this.computedFinalScene(scene, statementType))
        // 保证并发写入安全
        synchronized(writer) {
            this.doWriteTableCommentInfo(writer, tableName)
            sqlList.forEach {
                writer.appendLine(it.sql)
            }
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
            EmbedSpElPayload(it,configFlyweight.expressionParser)
        }
    }

    /**
     * 默认的写入文件开始信息
     */
    internal open fun doWriteFirstCommentInfo(writer: Writer) {
        if(initialCommentBlock == null){
            // 读取meta配置
            if(fileStartContentExpr != null){
                writer.appendLine(fileStartContentExpr!!.resolve(obtainContext()))
            }else{
                writer.appendLine("-- Generated at ${LocalDateTime.now().format(DEFAULT_FORMATTER)}")
            }
        }else{
            writer.appendLine(initialCommentBlock())
        }
    }


    /**
     * 默认的写入表备注信息
     */
    internal open fun doWriteTableCommentInfo(writer: Writer, tableName: String) {
        writer.append("-- ").append(tableName)
        val tableRef = configFlyweight.sqlTemplate.viewTable(Env.DEV, tableName)
        if (tableRef != null && !tableRef.tableComment.isNullOrBlank()) {
            writer.append(": ").append(tableRef.tableComment)
        }
        writer.appendLine()
    }

}