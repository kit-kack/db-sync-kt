package com.kit.dbsync.core.diff

import com.kit.dbsync.core.model.TableRow
import java.util.concurrent.atomic.AtomicLong

/**
 * 单张表数据对比期间的差异明细收集器。
 * 计数始终精确累加；明细按 [DiffRecorder.maxDetailRows] 截断；值在记录时立即快照。
 *
 * 由单个对比线程使用，自身无需线程安全（计数用原子类型仅为防止外部误用）。
 */
internal class DataDiffCollector(
    private val tableName: String,
    private val recorder: DiffRecorder,
) {
    private val insertedTotal = AtomicLong(0)
    private val deletedTotal = AtomicLong(0)
    private val modifiedTotal = AtomicLong(0)
    private val insertedRows = mutableListOf<DataRowDetail>()
    private val deletedRows = mutableListOf<DataRowDetail>()
    private val modifiedRows = mutableListOf<ModifiedRowDetail>()

    fun recordInserted(row: TableRow, primaryKeys: Collection<String>, allColumns: Collection<String>) {
        insertedTotal.incrementAndGet()
        if (insertedRows.size >= recorder.maxDetailRows) return
        val (pk, pkTruncated) = snapshot(primaryKeys, row)
        val (values, valuesTruncated) = snapshot(allColumns, row)
        insertedRows.add(DataRowDetail(primaryKeys = pk, values = values, truncated = pkTruncated || valuesTruncated))
    }

    fun recordDeleted(row: TableRow, primaryKeys: Collection<String>, allColumns: Collection<String>) {
        deletedTotal.incrementAndGet()
        if (deletedRows.size >= recorder.maxDetailRows) return
        val (pk, pkTruncated) = snapshot(primaryKeys, row)
        val (values, valuesTruncated) = snapshot(allColumns, row)
        deletedRows.add(DataRowDetail(primaryKeys = pk, values = values, truncated = pkTruncated || valuesTruncated))
    }

    fun recordModified(
        devRow: TableRow,
        testRow: TableRow,
        changedColumns: Collection<String>,
        primaryKeys: Collection<String>,
        note: String? = null,
    ) {
        modifiedTotal.incrementAndGet()
        if (modifiedRows.size >= recorder.maxDetailRows) return
        val (pk, pkTruncated) = snapshot(primaryKeys, devRow)
        var valueTruncated = pkTruncated
        val changes = changedColumns.map { column ->
            val devValue = DiffValueFormatter.format(devRow[column], recorder.maxValueLength)
            val testValue = DiffValueFormatter.format(testRow[column], recorder.maxValueLength)
            if (devValue.truncated || testValue.truncated) valueTruncated = true
            ColumnValueChange(column = column, dev = devValue.text, test = testValue.text)
        }
        modifiedRows.add(
            ModifiedRowDetail(
                primaryKeys = pk,
                changes = changes,
                truncated = valueTruncated,
                note = note,
            )
        )
    }

    fun finish(devRows: Long, testRows: Long, ignoredColumns: List<String>) {
        recorder.recordData(
            tableName,
            TableDataDiff(
                mode = "diff",
                compared = true,
                devRows = devRows,
                testRows = testRows,
                ignoredColumns = ignoredColumns,
                inserted = bucket(insertedTotal.get(), insertedRows),
                deleted = bucket(deletedTotal.get(), deletedRows),
                modified = bucket(modifiedTotal.get(), modifiedRows),
            )
        )
    }

    private fun <T> bucket(total: Long, rows: List<T>): DataDetailBucket<T> {
        val rowTruncated = when {
            rows.isEmpty() -> false
            rows.first() is DataRowDetail -> rows.any { (it as DataRowDetail).truncated }
            rows.first() is ModifiedRowDetail -> rows.any { (it as ModifiedRowDetail).truncated }
            else -> false
        }
        return DataDetailBucket(
            total = total,
            truncated = total > rows.size || rowTruncated,
            rows = rows.toList(),
        )
    }

    private fun snapshot(columns: Collection<String>, row: TableRow): Pair<Map<String, String?>, Boolean> {
        val map = LinkedHashMap<String, String?>()
        var truncated = false
        columns.forEach { column ->
            val formatted = DiffValueFormatter.format(row[column], recorder.maxValueLength)
            if (formatted.truncated) truncated = true
            map[column] = formatted.text
        }
        return map to truncated
    }
}
