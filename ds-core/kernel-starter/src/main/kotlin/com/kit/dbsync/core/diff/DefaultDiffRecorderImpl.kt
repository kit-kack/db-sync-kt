package com.kit.dbsync.core.diff

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.kit.dbsync.core.config.ConfigFlyweight
import com.kit.dbsync.core.config.property.GenerateProperty
import com.kit.dbsync.core.config.property.StructureDiffItem
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 默认的结构化差异采集器：线程安全，可在表任务并行执行期间并发写入。
 */
class DefaultDiffRecorderImpl(
    override val maxDetailRows: Int = DEFAULT_MAX_DETAIL_ROWS,
    override val maxValueLength: Int = DEFAULT_MAX_VALUE_LENGTH,
) : DiffRecorder {

    companion object {
        const val DEFAULT_MAX_DETAIL_ROWS = 10
        const val DEFAULT_MAX_VALUE_LENGTH = 4096
    }

    private class TableEntry {
        @Volatile
        var structure: TableStructureDiff? = null

        @Volatile
        var data: TableDataDiff? = null
        val customHandlers = CopyOnWriteArrayList<CustomHandledInfo>()
    }

    private val tableEntries = ConcurrentHashMap<String, TableEntry>()
    private val objectDiffs = CopyOnWriteArrayList<ObjectDiff>()
    private val customHandledInfos = CopyOnWriteArrayList<CustomHandledInfo>()

    private fun entry(tableName: String): TableEntry =
        tableEntries.computeIfAbsent(tableName.lowercase()) { TableEntry() }

    override fun recordStructure(tableName: String, diff: TableStructureDiff) {
        entry(tableName).structure = diff
    }

    override fun recordData(tableName: String, diff: TableDataDiff) {
        entry(tableName).data = diff
    }

    override fun recordObject(diff: ObjectDiff) {
        objectDiffs.add(diff)
    }

    override fun recordCustomHandled(tableName: String, phase: String, interceptor: String) {
        val info = CustomHandledInfo(table = tableName.lowercase(), phase = phase, interceptor = interceptor)
        entry(tableName).customHandlers.add(info)
        customHandledInfos.add(info)
    }

    /** 为某张表创建一次数据对比的明细收集器（由单个对比线程持有） */
    internal fun createDataCollector(tableName: String): DataDiffCollector =
        DataDiffCollector(tableName.lowercase(), this)

    override fun buildReport(scene: DiffSceneInfo, config: DiffRunConfig, generatedAt: String): DiffReport {
        var structureAdded = 0
        var structureModified = 0
        var structureRemoved = 0
        var dataInserted = 0L
        var dataModified = 0L
        var dataDeleted = 0L

        val tableDiffs = tableEntries.entries.sortedBy { it.key }.map { (name, entry) ->
            val structure = entry.structure
            val data = entry.data
            if (structure != null) {
                if (!structure.existsInTest && structure.existsInDev) structureAdded++
                if (structure.comment?.changed == true) structureModified++
                structure.columns.forEach {
                    when (it.change) {
                        "added" -> structureAdded++
                        "modified" -> structureModified++
                        "removed" -> structureRemoved++
                    }
                }
                structure.indexes.forEach {
                    when (it.change) {
                        "added" -> structureAdded++
                        "modified" -> structureModified++
                        "removed" -> structureRemoved++
                    }
                }
                structure.foreignKeys.forEach {
                    when (it.change) {
                        "added" -> structureAdded++
                        "modified" -> structureModified++
                        "removed" -> structureRemoved++
                    }
                }
            }
            if (data != null) {
                dataInserted += data.inserted.total
                dataModified += data.modified.total
                dataDeleted += data.deleted.total
            }
            TableDiff(
                name = name,
                structure = structure,
                data = data,
                customHandlers = entry.customHandlers.toList(),
            )
        }

        val objects = objectDiffs.sortedWith(
            compareBy({ it.kind }, { it.tableName ?: "" }, { it.name }, { it.change })
        )
        var objectAdded = 0
        var objectModified = 0
        var objectRemoved = 0
        var objectSkipped = 0
        objects.forEach {
            when (it.change) {
                "added" -> objectAdded++
                "modified" -> objectModified++
                "removed" -> objectRemoved++
                "skipped" -> objectSkipped++
            }
        }

        val truncated = tableDiffs.any { table ->
            val data = table.data
            data != null && (data.inserted.truncated || data.deleted.truncated || data.modified.truncated)
        }
        val comparedTables = tableDiffs.count {
            it.structure != null || it.data != null || it.customHandlers.isNotEmpty()
        }
        val tablesWithDiff = tableDiffs.count { tableHasDiff(it) }

        val summary = DiffSummary(
            tables = DiffTableSummary(compared = comparedTables, withDiff = tablesWithDiff),
            structure = ChangeCount(
                added = structureAdded,
                modified = structureModified,
                removed = structureRemoved,
            ),
            data = DataChangeCount(
                inserted = dataInserted,
                modified = dataModified,
                deleted = dataDeleted,
            ),
            objects = ChangeCount(
                added = objectAdded,
                modified = objectModified,
                removed = objectRemoved,
                skipped = objectSkipped,
            ),
            truncated = truncated,
            customHandledCount = customHandledInfos.size,
        )

        return DiffReport(
            scene = scene,
            generatedAt = generatedAt,
            config = config,
            summary = summary,
            tables = tableDiffs,
            objects = objects,
            customHandled = customHandledInfos.toList(),
        )
    }

    /**
     * 按当前运行配置生成完整差异报告并序列化为 JSON。
     */
    override fun buildReportJson(configFlyweight: ConfigFlyweight): String {
        val report = buildReport(
            scene = DiffSceneInfo(
                id = configFlyweight.profile,
                name = configFlyweight.profile,
            ),
            config = DiffRunConfig(
                tableDataSync = GenerateProperty.TABLE_DATA_SYNC.readValue(configFlyweight.genConfig),
                updateStatement = GenerateProperty.UPDATE_STATEMENT.readValue(configFlyweight.genConfig),
                structureDiffItems = StructureDiffItem.entries
                    .filter { it in configFlyweight.structureDiffItems }
                    .map { it.key },
                structureDiffDrop = configFlyweight.structureDiffDrop,
                ignoreColumns = configFlyweight.globalLowerIgnoreDiffColumns.sorted(),
            ),
            generatedAt = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
        )
        return jacksonObjectMapper().writerWithDefaultPrettyPrinter().writeValueAsString(report)
    }

    private fun tableHasDiff(table: TableDiff): Boolean {
        val structure = table.structure
        if (structure != null) {
            if (structure.existsInDev && !structure.existsInTest) return true
            if (structure.existsInDev != structure.existsInTest) return true
            if (structure.comment?.changed == true) return true
            if (structure.columns.isNotEmpty() || structure.indexes.isNotEmpty() || structure.foreignKeys.isNotEmpty()) {
                return true
            }
        }
        val data = table.data
        if (data != null) {
            if (data.inserted.total > 0 || data.modified.total > 0 || data.deleted.total > 0) return true
            if (data.mode == "fullOverwrite" && (data.devRows ?: 0L) > 0) return true
        }
        return false
    }
}
