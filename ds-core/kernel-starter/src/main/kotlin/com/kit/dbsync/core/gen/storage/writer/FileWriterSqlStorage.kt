// Created by kitkack on 2025/11/21.
package com.kit.dbsync.core.gen.storage.writer


import cn.hutool.core.util.IdUtil
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.property.MetaProperty
import com.kit.dbsync.core.diff.DiffRecorder
import com.kit.dbsync.core.event.FileRefreshEvent
import com.kit.dbsync.core.gen.storage.InitialCommentBlockFn
import com.kit.dbsync.core.gen.storage.WriterSqlStorage
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.result.StatementType
import java.io.File
import java.io.Writer
import java.nio.channels.Channels
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.io.path.Path
import kotlin.io.path.exists


object FileWriterSqlStorageConstant {
    const val LATEST_SUFFIX = "●latest●"
    const val DIFF_FILE_SUFFIX = "-diff.json"
}


class FileLimit(
    val fileCountInOneDayLimit: Int?,
    val dayCountLimit: Int?,
    val totalFileCountLimit: Int?
) {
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
    targetDirname: String? = null,
    initialCommentBlockFn: InitialCommentBlockFn?,
) :
    WriterSqlStorage(configFlyweight, initialCommentBlockFn) {
    val fileLimit = FileLimit.resolveFromText(MetaProperty.FILE_LIMIT.readValue(configFlyweight.metaConfig) ?: "")

    val finalDirname = targetDirname ?: configFlyweight.profile

    /**
     * 存放sql文件的目录
     */
    private val sqlDir by lazy {
        Path(System.getProperty("user.dir"), "sql", finalDirname)
    }

    /**
     * 存放计算sql文件的临时目录
     */
    private val tempSqlDir by lazy {
        Path(
            System.getProperty("user.dir"),
            "sql",
            finalDirname + "_temp_" + IdUtil.getSnowflakeNextId()
        )
    }

    /**
     * 是否拆分语句类型
     */
    override val isSplitStatementType = GenerateProperty.SQL_FILE_SPLIT.readBoolValue(configFlyweight.genConfig)

    private var diffRecorder: DiffRecorder? = null
    private val diffReportPublished = AtomicBoolean(false)

    /**
     * 初始化方法：重置最新标识，另外还会移除多余的文件
     */
    override fun init(diffRecorder: DiffRecorder?) {
        // 文件存储接管传入的全局差异采集器；diff.json 与 SQL 放在同一目录，共用文件命名、编号与清理逻辑
        this.diffRecorder = diffRecorder
        // 判断目录是否存在,不存在不需要筛选latest标识
        if (!sqlDir.exists()) return
        // 查看目录
        val dir = sqlDir.toFile()
        val list = dir.listFiles() ?: return
        // 获取所有阶段的文件并进行分组
        val (latestFileList, maxNumOfTody, toDeleteFiles) = resolveLatestFileItem(list, this.fileLimit)
        // 删除文件
        toDeleteFiles.forEach {
            Files.deleteIfExists(it)
        }
        if (latestFileList.isEmpty()) {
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
        // latestFileList 同时包含 diff 报告与 SQL 文件，已在上面按同一个 replaceSuffix 完成重命名
        // 完成之后，发布文件夹刷新事件
        configFlyweight.triggerEvent(FileRefreshEvent.INSTANCE)
    }

    /**
     * 关闭存储后，同步成功时输出本次 latest 差异报告。
     */
    override fun close() {
        super.close()
        publishDiffReportIfNeeded()
    }

    private fun publishDiffReportIfNeeded() {
        val recorder = diffRecorder ?: return
        if (!diffReportPublished.compareAndSet(false, true)) return
        val json = recorder.buildReportJson(configFlyweight)
        Files.createDirectories(sqlDir)
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        val target = sqlDir.resolve(
            "$date-${FileWriterSqlStorageConstant.LATEST_SUFFIX}${FileWriterSqlStorageConstant.DIFF_FILE_SUFFIX}"
        )
        Files.writeString(
            target,
            json,
            StandardCharsets.UTF_8,
            StandardOpenOption.CREATE,
            StandardOpenOption.TRUNCATE_EXISTING,
            StandardOpenOption.WRITE,
        )
        configFlyweight.triggerEvent(FileRefreshEvent.INSTANCE)
    }


    /**
     * 获取最终内容
     *
     * 触发[merged]合并后，根据（语句类型，命名空间）计算最终场景，
     * 从文件目录中读取对应最终文件的内容。
     */
    override fun doGetMergedContent(statementType: StatementType): String? {
        // 读取文件内容
        return Files.readString(Path(sqlDir.toString(), getLatestFilename(statementType)))
    }

    /**
     * 创建文件输出流
     */
    override fun createWriter(path: String): Writer {

        // 先看目录是否存在
        if (!tempSqlDir.exists()) {
            Files.createDirectories(tempSqlDir)
        }
        val filePath = Path(tempSqlDir.toString(), path)
        val parent = filePath.parent!!
        if (!Files.exists(parent)) {
            Files.createDirectory(parent)
        }
        return Files.newOutputStream(Path(tempSqlDir.toString(), path)).bufferedWriter(StandardCharsets.UTF_8)
    }


    private fun getLatestFilename(statementType: StatementType): String {
        val dateAspect = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
        return "$dateAspect-${FileWriterSqlStorageConstant.LATEST_SUFFIX}-${statementType.name.lowercase()}.sql"
    }


    /**
     * 做合并操作
     *
     * 将 tempSql/<namespace>/<sqlType>.sql 合并至 sqlDir 下的最终文件：
     * - 拆分语句类型时（sql-file-split=true），DDL 合并为 latest-ddl.sql，DML 合并为 latest-dml.sql；
     * - 未拆分时，所有语句合并为 latest-common.sql。
     *
     * 最终文件命名格式为 `{yyyy-MM-dd}-●latest●-{scene}.sql`，
     * 与[resolveLatestFileItem]/[init]的文件名解析规则保持一致。
     */
    override fun doMerged() {
        // 没有临时文件则无需合并
        if (!tempSqlDir.exists()) return
        // 确保目标目录存在
        if (!sqlDir.exists()) {
            Files.createDirectories(sqlDir)
        }
        // 临时文件路径格式：tempSqlDir/<namespace>/<sqlType>.sql
        // 按最终场景分组（忽略命名空间，全部内容按语句类型合并到一起）
        val statementTypeToFiles = mutableMapOf<StatementType, TreeMap<String, MutableList<Path>>>()
        val tempSqlDirname = tempSqlDir.fileName.toString()
        Files.walk(tempSqlDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) }
                .forEach { file ->
                    val namespace = file.parent?.fileName?.toString()?.let {
                        if (it == tempSqlDirname) "" else it
                    } ?: ""
                    val sqlKey = file.fileName.toString()
                    val sqlType = SqlType.lookupIfNotExists(sqlKey) ?: return@forEach
                    // DDL 按结构执行顺序（阶段 + 表间拓扑序）输出；DML 保持字典序
                    statementTypeToFiles.getOrPut(sqlType.statementType) {
                        TreeMap(if (sqlType.statementType == StatementType.DDL) namespaceComparator() else null)
                    }.getOrPut(namespace) {
                        mutableListOf()
                    }.add(file)
                }
        }
        statementTypeToFiles.forEach { (statementType, namespaceWithSqlFiles) ->
            if (namespaceWithSqlFiles.isEmpty()) {
                return@forEach
            }
            // 同场景内先按表聚合：同一张表的多个sqlType合并在一起，每张表只输出一次表名注释
            val filename = getLatestFilename(statementType)
            val target = Path(sqlDir.toString(), filename)
            FileChannel.open(
                target,
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING
            ).use { channel ->
                // 注释部分通过 NIO 通道包装的 Writer 写入（UTF-8）
                Channels.newWriter(channel, StandardCharsets.UTF_8).use { writer ->
                    doWriteFirstCommentInfo(writer)
                    writer.flush()
                    for ((tableName, sqlFiles) in namespaceWithSqlFiles) {
                        this.doWriteNamespaceCommentInfo(writer, tableName)
                        writer.flush()
                        // 临时文件名即 sqlKey（形如 010_delete / 022_update_diff / 030_insert），
                        // 而 Files.walk 的遍历顺序由文件系统决定、并不稳定；这里按前缀的 xxx_ 数字序号
                        // 显式排序，保证同一张表内的 SQL 严格按序号先后执行（先删、再改、最后插）。
                        for (path in sqlFiles.sortedWith(sqlFileComparator)) {
                            // 使用 NIO 通道直接传输临时文件字节（transferTo），
                            // 不走传统 IO / Java String 中转
                            FileChannel.open(path, StandardOpenOption.READ).use { sqlChannel ->
                                sqlChannel.transferTo(0, sqlChannel.size(), channel)
                            }
                        }
                    }
                }
            }
        }
        // 删除临时目录
        tempSqlDir.toFile().deleteRecursively()
        // 发布文件生成事件
        configFlyweight.triggerEvent(FileRefreshEvent.INSTANCE)
    }


}


/**
 * 合并临时 SQL 文件时的排序规则：按 sqlKey 前缀的 `xxx_` 数字序号升序。
 *
 * 数字序号即 [SqlType.sqlKey] 的书写顺序，也即 SQL 的执行顺序，例如
 * `010_delete` -> `022_update_diff` -> `030_insert`、`500_create_table` -> `530_drop_column`。
 * 数字按整数比较（不是字符串比较），避免位数不同时 `9_xxx` 排在 `10_xxx` 之后。
 *
 * 无法解析出数字前缀的文件（正常不会出现，[SqlType.lookupIfNotExists] 已过滤掉未知类型）
 * 统一排到最后，并以文件名二次排序，保证同一序号下的结果同样可复现。
 */
private val sqlFileComparator = compareBy<Path>(
    { resolveSqlKeyOrder(it) ?: Int.MAX_VALUE },
    { it.fileName.toString() }
)

/**
 * 解析 sqlKey 的文件名前缀数字，如 `010_delete` -> `10`；无数字前缀时返回 `null`。
 */
private fun resolveSqlKeyOrder(path: Path): Int? {
    val filename = path.fileName.toString()
    val separatorIndex = filename.indexOf('_').let { if (it < 0) filename.length else it }
    return filename.substring(0, separatorIndex).toIntOrNull()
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


internal fun resolveLatestFileItem(fileList: Array<File>, fileLimit: FileLimit): ResolveFileResult {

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
    if (fileLimit.dayCountLimit != null) {
        val end = nowDate.plusDays(0 - fileLimit.dayCountLimit.toLong()).format(pattern)
        // 过滤文件数量
        val iterator = fileAspectList.iterator()
        while (iterator.hasNext()) {
            val it = iterator.next()
            if (it.dayAspect < end) {
                iterator.remove()
                toDeleteFiles.add(it.file.toPath())
            }
        }
    }
    val now = nowDate.format(pattern)
    // 总的记录限制
    if (fileLimit.totalFileCountLimit != null) {
        var count = 0
        val iterator = fileAspectList.iterator()
        while (iterator.hasNext()) {
            val it = iterator.next()
            // 今日最新不计数
            if (it.dayAspect == now && it.otherAspect == FileWriterSqlStorageConstant.LATEST_SUFFIX) {
                continue
            }
            if (count >= fileLimit.totalFileCountLimit) {
                // 删除记录
                iterator.remove()
                toDeleteFiles.add(it.file.toPath())
                continue
            }

            count++
        }
    }


    val list = mutableListOf<LatestFileItem>()
    var maxNumOfToday = 0
    val todayLimitCount = fileLimit.fileCountInOneDayLimit ?: Int.MAX_VALUE
    var todayCount = 0
    // 今日数量限制
    for (fileAspect in fileAspectList) {
        // 非今日跳过
        if (fileAspect.dayAspect != now) {
            continue
        }
        if (FileWriterSqlStorageConstant.LATEST_SUFFIX == fileAspect.otherAspect) {
            list.add(LatestFileItem(fileAspect.scene, fileAspect.filename))
            // 今日最新不计数
            continue
        }
        fileAspect.otherAspect?.let {
            if (it.startsWith('(') && it.endsWith(')')) {
                val num = it.substring(1, it.length - 1).toIntOrNull()
                if (num != null && num > maxNumOfToday) {
                    maxNumOfToday = num
                }
            }
        }
        if (todayCount >= todayLimitCount) {
            toDeleteFiles.add(fileAspect.file.toPath())
            continue
        }

        todayCount++
    }
    return ResolveFileResult(
        list,
        maxNumOfToday,
        toDeleteFiles
    )
}
