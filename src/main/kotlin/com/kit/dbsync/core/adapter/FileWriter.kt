package com.kit.dbsync.core.adapter

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.FileEvent
import com.kit.dbsync.core.event.FileEventType
import com.kit.dbsync.core.gen.result.SqlResult
import com.kit.dbsync.core.utils.asTrue
import java.io.BufferedWriter
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.*
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.exists

internal const val LATEST_SUFFIX =  "●latest●"

private val ConfigFlyweight.isSqlFileSplit: Boolean
    get() = this.genConfig["sql-file-split"].asTrue()

private val ConfigFlyweight.retainOldFileCount: Int
    get() = this.genConfig["retain-old-file-count"]?.toString()?.toInt()?: 3

class OnceFrontRemark(
    val remark: String,
    val id: String = UUID.randomUUID().toString()
)

class FileWriter(private val configFlyweight: ConfigFlyweight) {

    /**
     * 文件输出流池
     */
    private val fileOutputStreamPool = ConcurrentHashMap<String, BufferedWriter>()
    /**
     * 存放sql文件的目录
     */
    private val sqlDir by lazy {
        Path(System.getProperty("user.dir"),"sql",configFlyweight.profile)
    }

    private val onceFrontRemarkRecordMap = mutableMapOf<String, MutableList<OnceFrontRemark>>()

    /**
     * 重置最新标识，另外还会移除多余的文件
     */
    fun resetLatest(){
        // 判断目录是否存在,不存在不需要筛选latest标识
        if(!sqlDir.exists()) return
        // 查看目录
        val dir = sqlDir.toFile()
        val list = dir.list() ?: return
        // 获取所有阶段的文件并进行分组
        val allStageFiles = list.asSequence()
            .filterNotNull()
            .sortedWith{ a, b ->
                if(a.endsWith(LATEST_SUFFIX)){
                    if(b.endsWith(LATEST_SUFFIX)) b.compareTo(a) else 1
                } else if(b.endsWith(LATEST_SUFFIX)) -1 else b.compareTo(a)
            }
            .groupBy {
                it.substring(it.lastIndexOf('-'))
            }
        // 开始处理每个阶段的文件： 删除或移除LATEST标志
        allStageFiles.values.forEach {
            var count = 0
            it.forEach { filename ->
                val path = Path(sqlDir.toString(),filename)
                if(count >= configFlyweight.retainOldFileCount){
                    Files.deleteIfExists(path)
                }else if(filename.contains(LATEST_SUFFIX)){
                    // 移除LATEST标志
                    Files.move(
                        path,
                        Path(sqlDir.toString(),filename.replace(LATEST_SUFFIX,   "${System.currentTimeMillis()}"))
                    )
                }
                count++
            }
        }
        // 完成之后，发布文件夹刷新事件
        configFlyweight.triggerEvent(FileEvent(FileEventType.REFRESH))
    }

    /**
     * 写入sql结果
     * @param tableName 表名
     * @param sqlList sql结果列表
     * @param scene 场景
     * @param onceFrontRemark 一次性前置输出，在对应场景下只会输出一次
     */
    fun write(tableName: String, sqlList: List<SqlResult>, scene: String? = null,onceFrontRemark: OnceFrontRemark? = null){
        if(sqlList.isEmpty()) return
        if(!configFlyweight.isSqlFileSplit){
            obtainWriterAndOutputSql(scene ?:"common",tableName,sqlList,onceFrontRemark)
            return
        }
        val map = sqlList.groupBy {
            it.sqlType.statementType
        }
        map.forEach { (statementType, sqlList) ->
            obtainWriterAndOutputSql("${if(scene == null) "" else "$scene-"}${statementType.name.lowercase()}",tableName,sqlList,onceFrontRemark)
        }
    }


    /**
     * 根据scene获取到对应的文件输出流
     */
    private fun obtainWriterAndOutputSql(scene: String, tableName: String,sqlList: List<SqlResult>,onceFrontRemark: OnceFrontRemark?){
        val writer = fileOutputStreamPool.computeIfAbsent(scene){
            createBufferedWriter(scene)
        }
        synchronized(writer) {
            if(onceFrontRemark != null){
                synchronized(onceFrontRemarkRecordMap){
                    val list = onceFrontRemarkRecordMap.computeIfAbsent(scene){
                        mutableListOf()
                    }
                    val isExist = list.any {
                        it === onceFrontRemark
                    }
                    if(!isExist){
                        list.add(onceFrontRemark)
                        writer.append(onceFrontRemark.remark)
                    }
                }

            }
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
        sqlList.forEach {
            writer.appendLine(it.sql)
        }
    }


    /**
     * 关闭所有文件输出流
     */
    fun close(){
        configFlyweight.sqlResultOutputHelper.finalOutputFilter()
        fileOutputStreamPool.values.forEach{
            it.close()
        }
        // 发布结束事件
        configFlyweight.triggerEvent(FileEvent(FileEventType.END))
    }

    /**
     * 创建文件输出流
     */
    private fun createBufferedWriter(scene: String): BufferedWriter {
        // 先看目录是否存在
        if(!sqlDir.exists()){
            Files.createDirectories(sqlDir)
        }
        val now = LocalDateTime.now()
        val filename = "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${LATEST_SUFFIX}-${scene}.sql"
        val fileLine = "-- 创建于 ${now.format(DateTimeFormatter.ofPattern("yyyy年MM月dd日 HH:mm:ss"))}\n"
        val writer = Files.newOutputStream(Path(sqlDir.toString(),filename)).bufferedWriter()
        writer.append(fileLine)
        // 发布创建开始事件
        configFlyweight.triggerEvent(FileEvent(FileEventType.GENERATE_START, filename))
        return writer
    }
}