// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer

import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.property.MetaProperty
import com.kit.dbsync.core.config.triggerEvent
import com.kit.dbsync.core.event.FileEvent
import com.kit.dbsync.core.event.FileEventType
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.result.StatementType
import java.io.File
import java.io.Writer
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import kotlin.io.path.Path
import kotlin.io.path.exists

object FileWriterSqlStorageConstant {
    const val LATEST_SUFFIX = "●latest●"
}

class FileLimit(
     val fileCountInOneDayLimit: Int?,
     val dayCountLimit: Int?,
     val totalFileCountLimit: Int?
){
    companion object {
        /**
         * 解析语法如下: 12 23 -
         */
        fun resolveFromText(text: String): FileLimit {
            val split = text.trim().split(' ')
            return FileLimit(
                split.getOrNull(0)?.toIntOrNull(),
                split.getOrNull(1)?.toIntOrNull(),
                split.getOrNull(2)?.toIntOrNull()
            )
        }
    }
}


class FileWriterSqlStorage(
    configFlyweight: ConfigFlyweight,
    private val targetDirname: String? = null,
    initialCommentBlockFn: InitialCommentBlockFn?,
) :
    WriterSqlStorage(configFlyweight, initialCommentBlockFn) {
    val sceneFilenameMapping = ConcurrentHashMap<String, String>()
    val fileLimit = FileLimit.resolveFromText(MetaProperty.FILE_LIMIT.readValue(configFlyweight.metaConfig) ?: "")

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
        val list = dir.listFiles() ?: return
        // 获取所有阶段的文件并进行分组
        val (latestFileList, maxNumOfTody,toDeleteFiles) = resolveLatestFileItem(list,this.fileLimit)
        // 删除文件
        toDeleteFiles.forEach {
            Files.deleteIfExists(it)
        }
        if(latestFileList.isEmpty()){
            return
        }
        val replaceSuffix = '(' + (maxNumOfTody + 1).toString().padStart(3, '0') + ')'
        latestFileList.forEach { file ->
            val path = Path(sqlDir.toString(), file.filename)
            // 移除LATEST标志
            Files.move(
                path,
                Path(
                    sqlDir.toString(),
                    file.filename.replace(FileWriterSqlStorageConstant.LATEST_SUFFIX, replaceSuffix)
                )
            )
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
        val filename =
            "${now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${FileWriterSqlStorageConstant.LATEST_SUFFIX}-${scene}.sql"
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


}
class LatestFileItem(
    val scene: String,
    val filename: String,
)



data class ResolveFileResult(
    val latestFileList: List<LatestFileItem>,
    val maxNumOfToday: Int,
    val toDeleteFiles: List<Path>
)

class FileAspect(
    val filename: String,
    val scene: String,
    val dayAspect: String,
    val otherAspect: String?,
    val file: File
)


private fun resolveLatestFileItem(fileList: Array<File>, fileLimit: FileLimit): ResolveFileResult {

    val fileAspectList = fileList.asSequence()
        .filter {
            it.isFile
        }
        .map {
            // 先统一转换为FileAspect
            //  0    1  2  3    4
            // yyyy-MM-dd-xxx-yyy.sql
            val filename = it.name
            val aspects = filename.split("-")
            val dayAspect =
                aspects.getOrElse(0) { "0000" } + "-" + aspects.getOrElse(1) { "00" } + "-" + aspects.getOrElse(2) { "00" }
            val otherAspect = aspects.getOrNull(3)
            val scene = aspects.getOrElse(4) { "" }
            FileAspect(
                filename = filename,
                scene = scene,
                dayAspect = dayAspect,
                otherAspect = otherAspect,
                file = it
            )
        }
        .sortedWith { a, b ->
            // 然后进行排序：
            // 1.先倒序日期
            b.dayAspect.compareTo(a.dayAspect).let {
                if (it != 0) {
                    return@sortedWith it
                }
            }
            // 2. 再倒序otherAspect
            val hasLatestForA = a.otherAspect?.contains(FileWriterSqlStorageConstant.LATEST_SUFFIX) ?: false
            val hasLatestForB = b.otherAspect?.contains(FileWriterSqlStorageConstant.LATEST_SUFFIX) ?: false
            hasLatestForB.compareTo(hasLatestForA).let {
                if (it != 0) {
                    return@sortedWith it
                }
            }
            Comparator.nullsLast(String::compareTo).compare(b.otherAspect, a.otherAspect).let {
                if (it != 0) {
                    return@sortedWith it
                }
            }


            // 3. 最后排序scene
            a.scene.compareTo(b.scene)
        }.toMutableList()


    val toDeleteFiles = mutableListOf<Path>()
    val nowDate = LocalDate.now()
    val pattern = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    // 最大天数限制
    if(fileLimit.dayCountLimit != null){
        val end = nowDate.plusDays(0 - fileLimit.dayCountLimit.toLong()).format(pattern)
        // 过滤文件数量
        val iterator = fileAspectList.iterator()
        while (iterator.hasNext()) {
            val it = iterator.next()
            if(it.dayAspect < end){
                iterator.remove()
                toDeleteFiles.add(it.file.toPath())
            }
        }
    }
    val now = nowDate.format(pattern)
    // 总的记录限制
    if(fileLimit.totalFileCountLimit != null){
        var count = 0
        val iterator = fileAspectList.iterator()
        while (iterator.hasNext()) {
            val it = iterator.next()
            // 今日最新不计数
            if(it.dayAspect == now && it.otherAspect == FileWriterSqlStorageConstant.LATEST_SUFFIX){
                continue
            }
            if(count >= fileLimit.totalFileCountLimit){
                // 删除记录
                iterator.remove()
                toDeleteFiles.add(it.file.toPath())
                continue
            }

            count ++
        }
    }


    val list = mutableListOf<LatestFileItem>()
    var maxNumOfToday = 0
    val todayLimitCount = fileLimit.fileCountInOneDayLimit ?: Int.MAX_VALUE
    var todayCount = 0
    // 今日数量限制
    for (fileAspect in fileAspectList) {
        // 非今日跳过
        if(fileAspect.dayAspect != now){
            continue
        }
        if(FileWriterSqlStorageConstant.LATEST_SUFFIX == fileAspect.otherAspect){
            list.add(LatestFileItem( fileAspect.scene, fileAspect.filename))
            // 今日最新不计数
            continue
        }
        fileAspect.otherAspect?.let {
            if (it.startsWith('(') && it.endsWith(')')) {
                val num = it.substring(1, it.length - 1).toIntOrNull()
                if(num != null && num > maxNumOfToday) {
                    maxNumOfToday = num
                }
            }
        }
        if(todayCount >= todayLimitCount){
            toDeleteFiles.add(fileAspect.file.toPath())
            continue
        }

        todayCount ++
    }
    return ResolveFileResult(
        list,
        maxNumOfToday,
        toDeleteFiles
    )
}