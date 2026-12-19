import type { ReactNode } from 'react'
import type { Database } from '@/store/scene'
import {
    DataBaseIcon,
    getDatabaseDisplay,
    hasDatabaseInfo,
} from '@/components/DatabaseSummary'
import type {
    ColumnDefinition,
    ForeignKeyDefinition,
    IndexDefinition,
    TableDiff,
} from './types'

export type DiffTone = 'add' | 'mod' | 'del' | 'muted'

export const CHANGE_META: Record<string, { label: string; tone: DiffTone }> = {
    added: { label: '新增', tone: 'add' },
    modified: { label: '修改', tone: 'mod' },
    removed: { label: '删除', tone: 'del' },
    skipped: { label: '仅目标端存在', tone: 'muted' },
}

export const FIELD_LABEL: Record<string, string> = {
    name: '名称',
    type: '类型',
    nullable: '可空',
    default: '默认值',
    comment: '注释',
    expression: '表达式',
    autoIncrement: '自增',
    generated: '生成列',
    columns: '列',
    attrs: '属性',
    referencedTable: '引用表',
    referencedColumns: '引用列',
    deleteRule: '删除规则',
    updateRule: '更新规则',
}

export const OBJECT_KIND_LABEL: Record<string, string> = {
    view: '视图',
    function: '函数',
    procedure: '存储过程',
    sequence: '序列',
    trigger: '触发器',
}

export const OBJECT_KIND_ORDER = ['view', 'function', 'procedure', 'sequence', 'trigger']

export const STRUCTURE_ITEM_LABEL: Record<string, string> = {
    basic: '基础表结构',
    index: '索引',
    foreignIndex: '外键',
    trigger: '触发器',
    function: '函数',
    procedure: '存储过程',
    view: '视图',
    sequence: '序列',
}

export const FULL_OVERWRITE_REASON: Record<string, string> = {
    fullMode: '全量覆盖模式（table-data-sync=full），本次不逐行对比数据',
    targetTableMissing: 'test 端不存在该表，改为全量覆盖，本次不逐行对比数据',
}

export const OBJECT_POLICY_LABEL: Record<string, string> = {
    'structure-diff-drop=false': '未开启 structure-diff-drop，仅目标端存在的对象只记录、不生成删除语句',
    targetTableMissingBasicDisabled: 'test 端表不存在且未开启 basic，该表触发器未生成',
}

export function ChangeTag({ change }: { change: string }) {
    const meta = CHANGE_META[change] ?? { label: change, tone: 'muted' as DiffTone }
    return <span className={`dv-tag dv-tone--${meta.tone}`}>{meta.label}</span>
}

export function NullValue() {
    return <span className="dv-null">NULL</span>
}

export function DisplayValue({ value }: { value: string | null | undefined }) {
    if (value === null || value === undefined) return <NullValue />
    if (value === '') return <span className="dv-null">空字符串</span>
    return <>{value}</>
}

export interface FieldEntry {
    key: string
    label: string
    value: string
}

export function columnEntries(def: ColumnDefinition): FieldEntry[] {
    return [
        { key: 'type', label: '类型', value: def.type ?? '' },
        { key: 'nullable', label: '可空', value: def.nullable ? '是' : '否' },
        { key: 'default', label: '默认值', value: def.defaultValue ?? '无' },
        { key: 'comment', label: '注释', value: def.comment ?? '' },
        { key: 'expression', label: '表达式', value: def.expression ?? '' },
        { key: 'autoIncrement', label: '自增', value: def.autoIncrement ? '是' : '否' },
        { key: 'generated', label: '生成列', value: def.generated ?? '' },
    ]
}

export function indexEntries(def: IndexDefinition): FieldEntry[] {
    return [
        { key: 'name', label: '名称', value: def.name },
        { key: 'type', label: '类型', value: def.type ?? '' },
        { key: 'columns', label: '列', value: (def.columns ?? []).join(', ') },
        {
            key: 'attrs',
            label: '属性',
            value: Object.entries(def.attrs ?? {})
                .map(([k, v]) => `${k}=${v}`)
                .join('; '),
        },
    ]
}

export function foreignKeyEntries(def: ForeignKeyDefinition): FieldEntry[] {
    return [
        { key: 'name', label: '名称', value: def.name },
        { key: 'columns', label: '列', value: (def.columns ?? []).join(', ') },
        { key: 'referencedTable', label: '引用表', value: def.referencedTable ?? '' },
        {
            key: 'referencedColumns',
            label: '引用列',
            value: (def.referencedColumns ?? []).join(', '),
        },
        { key: 'deleteRule', label: '删除规则', value: def.deleteRule ?? '' },
        { key: 'updateRule', label: '更新规则', value: def.updateRule ?? '' },
    ]
}

export function structureChangeCount(table: TableDiff): number {
    const s = table.structure
    if (!s) return 0
    let count = s.comment?.changed ? 1 : 0
    if (s.existsInDev && !s.existsInTest) count++
    count += s.columns.length + s.indexes.length + s.foreignKeys.length
    return count
}

export function dataTotals(table: TableDiff) {
    const d = table.data
    return {
        inserted: d?.inserted.total ?? 0,
        modified: d?.modified.total ?? 0,
        deleted: d?.deleted.total ?? 0,
        fullOverwrite: d?.mode === 'fullOverwrite',
        fullRows: d?.devRows ?? 0,
    }
}

export function tableHasDiff(table: TableDiff): boolean {
    const s = table.structure
    if (s) {
        if (s.existsInDev !== s.existsInTest) return true
        if (s.comment?.changed) return true
        if (s.columns.length > 0 || s.indexes.length > 0 || s.foreignKeys.length > 0) return true
    }
    const d = table.data
    if (d) {
        if (d.inserted.total > 0 || d.modified.total > 0 || d.deleted.total > 0) return true
        if (d.mode === 'fullOverwrite' && (d.devRows ?? 0) > 0) return true
    }
    return false
}

export function EmptyState({
    title,
    hint,
    action,
}: {
    title: string
    hint?: string
    action?: ReactNode
}) {
    return (
        <div className="dv-empty">
            <p className="dv-empty-title">{title}</p>
            {hint && <p className="dv-empty-hint">{hint}</p>}
            {action}
        </div>
    )
}

export function formatGeneratedAt(iso: string): string {
    if (!iso) return ''
    const date = new Date(iso)
    if (Number.isNaN(date.getTime())) return iso
    const pad = (n: number) => String(n).padStart(2, '0')
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(
        date.getHours(),
    )}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

export function EnvLegendItem({
    tone,
    label,
    database,
}: {
    tone: 'dev' | 'test'
    label: string
    database?: Database
}) {
    const showDb = hasDatabaseInfo(database)
    const { databaseName, url } = database ? getDatabaseDisplay(database) : { databaseName: '', url: '' }
    return (
        <span className="dv-legend-item">
            <i className={`dv-swatch dv-swatch--${tone}`} />
            <span className="dv-legend-role">{label}</span>
            {showDb && database && (
                <span className="dv-legend-db">
                    <span className="dv-legend-icon">
                        <DataBaseIcon type={database.dialect} />
                    </span>
                    <span className="dv-legend-db-text">
                        <span className="dv-legend-name">{databaseName}</span>
                        <span className="dv-legend-url">{url}</span>
                    </span>
                </span>
            )}
        </span>
    )
}
