package com.kit.dbsync.core.diff

/**
 * 一次同步运行产出的可视化差异报告模型。
 *
 * 报告由对比引擎在判定差异的代码点直接采集，保证与本次生成的 SQL 依据一致；
 * 仅作为运行产物输出给前端展示，不参与 SQL 生成逻辑。
 */
data class DiffReport(
    val schemaVersion: Int = 1,
    val scene: DiffSceneInfo,
    val direction: DiffDirectionInfo = DiffDirectionInfo(),
    val generatedAt: String,
    val config: DiffRunConfig,
    val summary: DiffSummary,
    val tables: List<TableDiff> = emptyList(),
    val objects: List<ObjectDiff> = emptyList(),
    val customHandled: List<CustomHandledInfo> = emptyList(),
)

data class DiffSceneInfo(
    val id: String,
    val name: String,
)

data class DiffDirectionInfo(
    val source: String = "dev",
    val target: String = "test",
    val note: String = "生成的 SQL 将 test 调整为 dev",
)

data class DiffRunConfig(
    val tableDataSync: String? = null,
    val updateStatement: String? = null,
    val structureDiffItems: List<String> = emptyList(),
    val structureDiffDrop: Boolean = false,
    val ignoreColumns: List<String> = emptyList(),
)

data class DiffSummary(
    val tables: DiffTableSummary = DiffTableSummary(),
    val structure: ChangeCount = ChangeCount(),
    val data: DataChangeCount = DataChangeCount(),
    val objects: ChangeCount = ChangeCount(),
    val truncated: Boolean = false,
    val customHandledCount: Int = 0,
)

data class DiffTableSummary(
    val compared: Int = 0,
    val withDiff: Int = 0,
)

data class ChangeCount(
    val added: Int = 0,
    val modified: Int = 0,
    val removed: Int = 0,
    val skipped: Int = 0,
)

data class DataChangeCount(
    val inserted: Long = 0,
    val modified: Long = 0,
    val deleted: Long = 0,
)

/**
 * 表级差异：结构差异与数据差异分阶段记录，可同时存在。
 */
data class TableDiff(
    val name: String,
    val structure: TableStructureDiff? = null,
    val data: TableDataDiff? = null,
    val customHandlers: List<CustomHandledInfo> = emptyList(),
)

data class CustomHandledInfo(
    val table: String,
    val phase: String,
    val interceptor: String,
)

// =========================== 表结构 ===========================

data class ValueChange(
    val dev: String? = null,
    val test: String? = null,
    val changed: Boolean = false,
)

data class ColumnDefinition(
    val name: String,
    val type: String? = null,
    val nullable: Boolean = true,
    val defaultValue: String? = null,
    val comment: String? = null,
    val autoIncrement: Boolean = false,
    val generated: String? = null,
    val expression: String? = null,
)

data class ColumnChange(
    val name: String,
    /** added / modified / removed */
    val change: String,
    val dev: ColumnDefinition? = null,
    val test: ColumnDefinition? = null,
    val changedFields: List<String> = emptyList(),
)

data class IndexDefinition(
    val name: String,
    val type: String? = null,
    val columns: List<String> = emptyList(),
    val attrs: Map<String, String> = emptyMap(),
)

data class IndexChange(
    val name: String,
    /** added / modified / removed */
    val change: String,
    val dev: IndexDefinition? = null,
    val test: IndexDefinition? = null,
    val changedFields: List<String> = emptyList(),
)

data class ForeignKeyDefinition(
    val name: String,
    val columns: List<String> = emptyList(),
    val referencedTable: String? = null,
    val referencedColumns: List<String> = emptyList(),
    val deleteRule: String? = null,
    val updateRule: String? = null,
)

data class ForeignKeyChange(
    val name: String,
    /** added / modified / removed */
    val change: String,
    val dev: ForeignKeyDefinition? = null,
    val test: ForeignKeyDefinition? = null,
    val changedFields: List<String> = emptyList(),
)

data class TableStructureDiff(
    val existsInDev: Boolean = true,
    val existsInTest: Boolean = true,
    val comment: ValueChange? = null,
    val columns: List<ColumnChange> = emptyList(),
    val indexes: List<IndexChange> = emptyList(),
    val foreignKeys: List<ForeignKeyChange> = emptyList(),
    val comparedItems: List<String> = emptyList(),
)

// =========================== 表数据 ===========================

data class DataRowDetail(
    val primaryKeys: Map<String, String?> = emptyMap(),
    /** added / removed 行的全部列值（键为小写列名，null 表示 SQL NULL） */
    val values: Map<String, String?> = emptyMap(),
    val truncated: Boolean = false,
    val note: String? = null,
)

data class ColumnValueChange(
    val column: String,
    val dev: String? = null,
    val test: String? = null,
)

data class ModifiedRowDetail(
    val primaryKeys: Map<String, String?> = emptyMap(),
    val changes: List<ColumnValueChange> = emptyList(),
    val truncated: Boolean = false,
    val note: String? = null,
)

data class DataDetailBucket<T>(
    /** 该类差异的总行数（始终精确） */
    val total: Long = 0,
    /** 明细是否被截断（明细超过上限或单值被截断） */
    val truncated: Boolean = false,
    val rows: List<T> = emptyList(),
)

data class TableDataDiff(
    /** diff：行级差异对比；fullOverwrite：全量覆盖，不做行级对比 */
    val mode: String = "diff",
    val compared: Boolean = true,
    /** fullMode / targetTableMissing */
    val reason: String? = null,
    val devRows: Long? = null,
    val testRows: Long? = null,
    val ignoredColumns: List<String> = emptyList(),
    val inserted: DataDetailBucket<DataRowDetail> = DataDetailBucket(),
    val deleted: DataDetailBucket<DataRowDetail> = DataDetailBucket(),
    val modified: DataDetailBucket<ModifiedRowDetail> = DataDetailBucket(),
)

// =========================== schema 对象 ===========================

data class ObjectDiff(
    /** function / procedure / view / sequence / trigger */
    val kind: String,
    val name: String,
    val tableName: String? = null,
    /** added / modified / removed / skipped */
    val change: String,
    val dev: String? = null,
    val test: String? = null,
    val reasons: List<String> = emptyList(),
    /** skipped 时的策略说明，例如 structure-diff-drop=false */
    val policy: String? = null,
)
