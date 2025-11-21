// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.SqlTemplate
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.FileEvent
import com.kit.dbsync.core.event.FileEventType
import com.kit.dbsync.core.gen.result.StatementType
import com.kit.dbsync.core.gen.storage.SqlStorage
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.gen.storage.computedFinalScene
import com.kit.dbsync.core.utils.asTrue
import java.io.Writer
import java.nio.file.Files
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.exists


fun SqlTemplate.useFileStorage(block: ()-> Unit): SqlStorage{
    val storage = FileWriterSqlStorage(this.configFlyweight)

    this.configFlyweight.sqlStorage = storage
    block()
    this.configFlyweight.sqlStorage = null
    return storage
}

internal const val LATEST_SUFFIX =  "●latest●"

private val ConfigFlyweight.isSqlFileSplit: Boolean
    get() = this.genConfig["sql-file-split"].asTrue()

private val ConfigFlyweight.retainOldFileCount: Int
    get() = this.genConfig["retain-old-file-count"]?.toString()?.toInt()?: 3

class FileWriterSqlStorage(private val configFlyweight: ConfigFlyweight)
    : WriterSqlStorage(configFlyweight.isSqlFileSplit,configFlyweight.sqlTemplate) {
    val sceneFilenameMapping = ConcurrentHashMap<String, String>()

    /**
     * 存放sql文件的目录
     */
    private val sqlDir by lazy {
        Path(System.getProperty("user.dir"),"sql",configFlyweight.profile)
    }


    /**
     * 初始化方法：重置最新标识，另外还会移除多余的文件
     */
    override fun init() {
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
     * 结束方法
     */
    override fun close() {
        super.close()
        // 发布文件生成结束事件
        configFlyweight.triggerEvent(FileEvent(FileEventType.END))
    }

    /**
     * 创建文件输出流
     */
    override fun createWriter(scene: String): Writer {
        // 先看目录是否存在
        if(!sqlDir.exists()){
            Files.createDirectories(sqlDir)
        }
        val now = LocalDateTime.now()
        val filename = "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${LATEST_SUFFIX}-${scene}.sql"
        this.sceneFilenameMapping[filename] = scene
        val writer = Files.newOutputStream(Path(sqlDir.toString(),filename)).bufferedWriter()
        // 发布创建开始事件
        configFlyweight.triggerEvent(FileEvent(FileEventType.GENERATE_START, filename))
        return writer
    }

    /**
     * 获取最终内容
     */
    override fun getFinalContent(
        scene: String?,
        statementType: StatementType?
    ): String? {
        val finalScene = computedFinalScene(scene, statementType)
        val filename = sceneFilenameMapping[finalScene] ?: return null
        // 读取文件内容
        return Files.readString(Path(sqlDir.toString(),filename))
    }
}