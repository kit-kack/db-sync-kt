// 与后端 com.kit.dbsync.core.diff.DiffModels 对应的可视化差异报告模型

export interface ChangeCount {
    added: number
    modified: number
    removed: number
    skipped: number
}

export interface DiffReport {
    schemaVersion: number
    scene: { id: string; name: string }
    direction: { source: string; target: string; note: string }
    generatedAt: string
    config: {
        tableDataSync?: string | null
        updateStatement?: string | null
        structureDiffItems: string[]
        structureDiffDrop: boolean
        ignoreColumns: string[]
    }
    summary: {
        tables: { compared: number; withDiff: number }
        structure: ChangeCount
        data: { inserted: number; modified: number; deleted: number }
        objects: ChangeCount
        truncated: boolean
        customHandledCount: number
    }
    tables: TableDiff[]
    objects: ObjectDiff[]
    customHandled: CustomHandledInfo[]
}

export interface CustomHandledInfo {
    table: string
    phase: string
    interceptor: string
}

export interface TableDiff {
    name: string
    structure?: TableStructureDiff | null
    data?: TableDataDiff | null
    customHandlers?: CustomHandledInfo[]
}

export interface ValueChange {
    dev?: string | null
    test?: string | null
    changed: boolean
}

export interface ColumnDefinition {
    name: string
    type?: string | null
    nullable: boolean
    defaultValue?: string | null
    comment?: string | null
    autoIncrement: boolean
    generated?: string | null
    expression?: string | null
}

export interface ColumnChange {
    name: string
    change: string
    dev?: ColumnDefinition | null
    test?: ColumnDefinition | null
    changedFields: string[]
}

export interface IndexDefinition {
    name: string
    type?: string | null
    columns: string[]
    attrs: Record<string, string>
}

export interface IndexChange {
    name: string
    change: string
    dev?: IndexDefinition | null
    test?: IndexDefinition | null
    changedFields: string[]
}

export interface ForeignKeyDefinition {
    name: string
    columns: string[]
    referencedTable?: string | null
    referencedColumns: string[]
    deleteRule?: string | null
    updateRule?: string | null
}

export interface ForeignKeyChange {
    name: string
    change: string
    dev?: ForeignKeyDefinition | null
    test?: ForeignKeyDefinition | null
    changedFields: string[]
}

export interface TableStructureDiff {
    existsInDev: boolean
    existsInTest: boolean
    comment?: ValueChange | null
    columns: ColumnChange[]
    indexes: IndexChange[]
    foreignKeys: ForeignKeyChange[]
    comparedItems: string[]
}

export interface DataRowDetail {
    primaryKeys: Record<string, string | null>
    values: Record<string, string | null>
    truncated: boolean
    note?: string | null
}

export interface ColumnValueChange {
    column: string
    dev?: string | null
    test?: string | null
}

export interface ModifiedRowDetail {
    primaryKeys: Record<string, string | null>
    changes: ColumnValueChange[]
    truncated: boolean
    note?: string | null
}

export interface DataDetailBucket<T> {
    total: number
    truncated: boolean
    rows: T[]
}

export interface TableDataDiff {
    mode: string
    compared: boolean
    reason?: string | null
    devRows?: number | null
    testRows?: number | null
    ignoredColumns: string[]
    inserted: DataDetailBucket<DataRowDetail>
    deleted: DataDetailBucket<DataRowDetail>
    modified: DataDetailBucket<ModifiedRowDetail>
}

export interface ObjectDiff {
    kind: string
    name: string
    tableName?: string | null
    change: string
    dev?: string | null
    test?: string | null
    reasons: string[]
    policy?: string | null
}

export interface DiffViewerModalProps {
    opened: boolean
    onClose: () => void
    filename: string | null
    sceneId: string
    domain: string
}
