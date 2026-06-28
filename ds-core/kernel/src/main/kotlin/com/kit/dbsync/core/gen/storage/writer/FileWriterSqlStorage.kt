// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.FileEvent
import com.kit.dbsync.core.event.FileEventType
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.result.StatementType
import java.io.Writer
import java.nio.file.Files
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.exists


internal const val LATEST_SUFFIX = "●latest●"

class FileWriterSqlStorage(
    configFlyweight: ConfigFlyweight,
    private val targetDirname: String? = null,
    initialCommentBlockFn: InitialCommentBlockFn?,
) :
    WriterSqlStorage(configFlyweight, initialCommentBlockFn) {
    val sceneFilenameMapping = ConcurrentHashMap<String, String>()

    /**
     * 存放sql文件的目录
     */
    private val sqlDir by lazy {
        Path(System.getProperty("user.dir"), "sql", targetDirname ?: configFlyweight.profile)
    }

    /**
     * 是否拆分语句类型
     */
    override val isSplitStatementType = GenerateProperty.SQL_FILE_SPLIT.readBoolValue(configFlyweight.genConfig)

    /**
     * 初始化方法：重置最新标识，另外还会移除多余的文件
     */
    override fun init() {
        // 判断目录是否存在,不存在不需要筛选latest标识
        if (!sqlDir.exists()) return
        // 查看目录
        val dir = sqlDir.toFile()
        val list = dir.list() ?: return
        // 获取所有阶段的文件并进行分组
        val fileList = resolveFileItemFromFileList(list)
        val allStageFiles = fileList
            .asSequence()
            .sortedBy { it.num }
            .groupBy { it.scene }
        // 开始处理每个阶段的文件： 删除或移除LATEST标志
        val retainOldFileCount = GenerateProperty.RETAIN_OLD_FILE_COUNT.readValue(configFlyweight.genConfig) ?: 3
        var maxNum = 0
        allStageFiles.values.forEach {
            var count = 0
            it.forEach { file ->
                val num = file.num
                if (num != null && num > maxNum) maxNum = num

                if (count >= retainOldFileCount) {
                    val path = Path(sqlDir.toString(), file.filename)
                    Files.deleteIfExists(path)
                }
                count++
            }
        }
        val replaceSuffix = '(' + (maxNum + 1).toString().padStart(3, '0') + ')'
        allStageFiles.values.forEach {
            it.forEach { file ->
                if (file.num == null) {
                    val path = Path(sqlDir.toString(), file.filename)
                    // 移除LATEST标志
                    Files.move(
                        path,
                        Path(sqlDir.toString(), file.filename.replace(LATEST_SUFFIX, replaceSuffix))
                    )
                }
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
        if (!sqlDir.exists()) {
            Files.createDirectories(sqlDir)
        }
        val now = LocalDateTime.now()
        val filename = "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${LATEST_SUFFIX}-${scene}.sql"
        this.sceneFilenameMapping[filename] = scene
        val writer = Files.newOutputStream(Path(sqlDir.toString(), filename)).bufferedWriter()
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
        return Files.readString(Path(sqlDir.toString(), filename))
    }

    /**
     * 从 yyyy-MM-dd-(num)-scene.sql 中解析出 num
     */
    private fun resolveNumFromFilename(filename: String, currentDatePrefix: String): Int? {
        if (!filename.startsWith(currentDatePrefix)) return null
        val aspects = filename.split("-")
        if (aspects.size < 4) return null
        val numAspect = aspects[3]
        if (numAspect.startsWith('(') && numAspect.endsWith(')')) {
            return try {
                numAspect.substring(1, numAspect.length - 1).toInt()
            } catch (_: Exception) {
                null
            }
        }
        return null
    }


}

class FileItem(
    val num: Int?,
    val scene: String,
    val filename: String,
)


private fun resolveFileItemFromFileList(fileList: Array<String>): List<FileItem> {
    val list = mutableListOf<FileItem>()
    val now = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
    for (filename in fileList) {
        if (!filename.startsWith(now)) {
            continue
        }
        val aspects = filename.split("-")
        if (aspects.size != 5) {
            continue
        }
        val numAspect = aspects[3]
        val num: Int
        if (numAspect.startsWith('(') && numAspect.endsWith(')')) {
            try {
                list.add(FileItem(numAspect.substring(1, numAspect.length - 1).toInt(), aspects[4], filename))
            } catch (_: Exception) {
                continue
            }
        } else if (LATEST_SUFFIX == numAspect) {
            list.add(FileItem(null, aspects[4], filename))
        }
    }
    return list
}