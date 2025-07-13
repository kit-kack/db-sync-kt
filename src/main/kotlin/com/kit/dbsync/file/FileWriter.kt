// Created by kitkack on 2025/7/6.
package com.kit.dbsync.file

import com.kit.dbsync.config.ConfigFlyweight
import com.kit.dbsync.config.Env
import com.kit.dbsync.gen.SqlResult
import com.kit.dbsync.model.viewTable
import com.kit.dbsync.utils.asBoolean
import com.kit.kitool.console.color.Colorful
import com.kit.kitool.console.core.PresetFont
import java.awt.Color
import java.io.BufferedWriter
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.exists


internal val SQL_DIR = Path(System.getProperty("user.dir"),"sql")
internal const val LATEST_SUFFIX =  "●latest●.sql"

private val ConfigFlyweight.isSqlFileSplit: Boolean
    get() = this.config["sql-file-split"].asBoolean() == true

private val ConfigFlyweight.retainOldFileCount: Int
    get() = this.config["retain-old-file-count"]?.toString()?.toInt()?: 3

class FileWriter(
    val configFlyweight: ConfigFlyweight){
    /**
     * 文件输出流池
     */
    private val fileOutputStreamPool = ConcurrentHashMap<String, BufferedWriter>()


    /**
     * 重置最新标识，另外还会移除多余的文件
     */
    fun resetLatest(){
        // 判断目录是否存在,不存在不需要筛选latest标识
        if(!SQL_DIR.exists()) return
        // 查看目录
        val dir = SQL_DIR.toFile()
        val list = dir.list() ?: return
        // 获取所有阶段的文件并进行分组
        val allStageFiles = list.asSequence()
            .filterNotNull()
            .filter { it.startsWith(configFlyweight.profile+'-') }
            .sortedWith(Comparator { a, b ->
               if(a.endsWith(LATEST_SUFFIX)){
                   if(b.endsWith(LATEST_SUFFIX)) a.compareTo(b) else -1
               } else if(b.endsWith(LATEST_SUFFIX)) -1 else a.compareTo(b)
           })
            .groupBy {
                val offset = (configFlyweight.profile + '-').length
                val next = it.indexOf('-',offset)
                it.substring(offset,next)
            }
        // 开始处理每个阶段的文件： 删除或移除LATEST标志
        allStageFiles.values.forEach {
            var count = 0
            it.forEach { filename ->
                val path = Path(SQL_DIR.toString(),filename)
                if(count >= configFlyweight.retainOldFileCount){
                    Files.deleteIfExists(path)
                }else if(filename.endsWith(LATEST_SUFFIX)){
                    // 移除LATEST标志
                    Files.move(
                        path,
                        Path(SQL_DIR.toString(),filename.replace(LATEST_SUFFIX,   "${System.currentTimeMillis()}.sql"))
                    )
                }
                count++
            }
        }
    }

    /**
     * 写入sql结果
     * @param tableName 表名
     * @param sqlList sql结果列表
     * @param scene 场景
     */
    fun write(tableName: String, sqlList: List<SqlResult>, scene: String? = null){
        if(sqlList.isEmpty()) return
        if(!configFlyweight.isSqlFileSplit){
            obtainWriterAndOutputSql(scene ?:"common",tableName,sqlList)
            return
        }
        val map = sqlList.groupBy {
            it.sqlType.statementType
        }
        map.forEach { (statementType, sqlList) ->
            obtainWriterAndOutputSql("${if(scene == null) "" else "$scene-"}${statementType.name.lowercase()}",tableName,sqlList)
        }
    }


    /**
     * 根据scene获取到对应的文件输出流
     */
    private fun obtainWriterAndOutputSql(scene: String, tableName: String,sqlList: List<SqlResult>){
        val writer = fileOutputStreamPool.computeIfAbsent(scene){
            createBufferedWriter(configFlyweight.profile,scene)
        }
        synchronized(writer) {
            // 并发控制
            outputSqlResultList(writer,tableName,sqlList)
        }
    }

    /**
     * 输出sql结果列表
     */
    private fun outputSqlResultList(writer: BufferedWriter,tableName: String, sqlList: List<SqlResult>){
        writer.append("-- ").append(tableName)
        val tableRef = configFlyweight.sqlTemplate.viewTable(Env.DEV,tableName)
        if(tableRef != null && !tableRef.tableComment.isNullOrBlank()){
            writer.append(": ").append(tableRef.tableComment)
        }
        writer.appendLine()
        val prefix = Colorful.of().append('[')
            .fontColor(Color.RED).append(configFlyweight.profile).resetStyle()
            .append("]>>> ")
            .endWithStr()
        sqlList.forEach {
            Colorful.of().append(prefix)
                .font(PresetFont.BOLD).fontColor(Color.GREEN).append(tableName).resetStyle()
                .append(" : ").append(it.sqlType.remark)
                .endWithPrintln()

            for (sql in it.sql.split("\n")) {
                Colorful.of().append(prefix)
                    .fontColor(Color(60, 144, 82)).append(sql).resetStyle()
                    .endWithPrintln()
            }
            writer.appendLine(it.sql)
        }
    }


    /**
     * 关闭所有文件输出流
     */
    fun close(){
        fileOutputStreamPool.values.forEach{
            it.close()
        }
    }
}



/**
 * 创建文件输出流
 */
private fun createBufferedWriter(profile: String, scene: String): BufferedWriter {
    // 先看目录是否存在
    if(!SQL_DIR.exists()){
        Files.createDirectories(SQL_DIR)
    }
    val now = LocalDateTime.now()
    val filename = "${profile}-${scene}-${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${LATEST_SUFFIX}"
    val fileLine = "-- 创建于 ${now.format(DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm:ss"))}\n"
    val writer = Files.newOutputStream(Path(SQL_DIR.toString(),filename)).bufferedWriter()
    writer.append(fileLine)
    return writer
}