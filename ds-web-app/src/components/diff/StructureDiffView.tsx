import { RiErrorWarningLine } from '@remixicon/react'
import {
    CHANGE_META,
    ChangeTag,
    DisplayValue,
    EnvLegendItem,
    EmptyState,
    FIELD_LABEL,
    STRUCTURE_ITEM_LABEL,
    columnEntries,
    foreignKeyEntries,
    indexEntries,
    type FieldEntry,
} from './primitives'
import type { Database } from '@/store/scene'
import type { TableStructureDiff } from './types'

interface DefinitionLike {
    name: string
}

interface ChangeLike<D> {
    name: string
    change: string
    dev?: D | null
    test?: D | null
    changedFields: string[]
}

function DefValue({ value }: { value: string | undefined }) {
    if (value === undefined || value === '') return <span className="dv-muted">—</span>
    return <>{value}</>
}

function DefinitionFields<D>({
    def,
    entries,
}: {
    def: D | null | undefined
    entries: (def: D) => FieldEntry[]
}) {
    if (!def) return null
    const fields = entries(def).filter((e) => e.key !== 'name' && e.value !== '')
    return (
        <div className="dv-def-grid">
            {fields.map((field) => (
                <div className="dv-def-item" key={field.key}>
                    <span className="dv-def-label">{field.label}</span>
                    <span className="dv-def-value">{field.value}</span>
                </div>
            ))}
        </div>
    )
}

function ModifiedFields({
    dev,
    test,
    changedFields,
}: {
    dev: FieldEntry[]
    test: FieldEntry[]
    changedFields: string[]
}) {
    const devMap = new Map(dev.map((e) => [e.key, e]))
    const testMap = new Map(test.map((e) => [e.key, e]))
    const fields =
        changedFields.length > 0
            ? changedFields
            : dev
                  .map((e) => e.key)
                  .filter((key) => (devMap.get(key)?.value ?? '') !== (testMap.get(key)?.value ?? ''))
    return (
        <div className="dv-field-rows">
            {fields.map((key) => (
                <div className="dv-field-row" key={key}>
                    <span className="dv-field-label">{FIELD_LABEL[key] ?? key}</span>
                    <span className="dv-field-cell dv-field-cell--dev">
                        <DefValue value={devMap.get(key)?.value} />
                    </span>
                    <span className="dv-field-cell dv-field-cell--test">
                        <DefValue value={testMap.get(key)?.value} />
                    </span>
                </div>
            ))}
        </div>
    )
}

function StructureChange<D extends DefinitionLike>({
    item,
    entries,
}: {
    item: ChangeLike<D>
    entries: (def: D) => FieldEntry[]
}) {
    const tone = CHANGE_META[item.change]?.tone ?? 'muted'
    const modified = item.change === 'modified'
    return (
        <article className={`dv-change dv-tone--${tone}`}>
            <header className="dv-change-head">
                <span className="dv-change-name">{item.name}</span>
                <ChangeTag change={item.change} />
            </header>
            <div className="dv-change-body">
                {modified && item.dev && item.test ? (
                    <ModifiedFields
                        dev={entries(item.dev)}
                        test={entries(item.test)}
                        changedFields={item.changedFields}
                    />
                ) : (
                    <DefinitionFields def={item.dev ?? item.test} entries={entries} />
                )}
            </div>
        </article>
    )
}

function StructureGroup<D extends DefinitionLike>({
    title,
    changes,
    entries,
}: {
    title: string
    changes: ChangeLike<D>[]
    entries: (def: D) => FieldEntry[]
}) {
    if (changes.length === 0) return null
    const counts = { added: 0, modified: 0, removed: 0 }
    changes.forEach((c) => {
        if (c.change === 'added') counts.added++
        else if (c.change === 'modified') counts.modified++
        else if (c.change === 'removed') counts.removed++
    })
    return (
        <section className="dv-section">
            <header className="dv-section-head">
                <h3 className="dv-section-title">{title}</h3>
                <span className="dv-section-count">{changes.length} 处</span>
                <span className="dv-section-breakdown">
                    {counts.added > 0 && <span className="dv-mini dv-tone--add">新增 {counts.added}</span>}
                    {counts.modified > 0 && (
                        <span className="dv-mini dv-tone--mod">修改 {counts.modified}</span>
                    )}
                    {counts.removed > 0 && <span className="dv-mini dv-tone--del">删除 {counts.removed}</span>}
                </span>
            </header>
            <div className="dv-change-list">
                {changes.map((item, index) => (
                    <StructureChange key={`${item.name}:${item.change}:${index}`} item={item} entries={entries} />
                ))}
            </div>
        </section>
    )
}

export function StructureDiffView({
    structure,
    devInfo,
    testInfo,
}: {
    structure: TableStructureDiff
    devInfo?: Database
    testInfo?: Database
}) {
    const hasChanges =
        !structure.existsInTest ||
        structure.comment?.changed ||
        structure.columns.length > 0 ||
        structure.indexes.length > 0 ||
        structure.foreignKeys.length > 0
    const hasModified =
        structure.comment?.changed ||
        structure.columns.some((c) => c.change === 'modified') ||
        structure.indexes.some((c) => c.change === 'modified') ||
        structure.foreignKeys.some((c) => c.change === 'modified')

    return (
        <div className="dv-stack">
            {!structure.existsInTest && (
                <div className="dv-notice dv-notice--warn">
                    <RiErrorWarningLine size={15} />
                    <span>
                        test 端不存在该表，按 dev 端结构
                        {structure.comparedItems.includes('basic')
                            ? '生成建表语句（表内字段、索引、外键均为新增）'
                            : '缺少 basic 对比项，不会生成建表语句'}
                    </span>
                </div>
            )}

            {hasModified && (
                <div className="dv-legend dv-legend--panel">
                    <span className="dv-legend-spacer" aria-hidden />
                    <EnvLegendItem tone="dev" label="dev（基准）" database={devInfo} />
                    <EnvLegendItem tone="test" label="test（目标）" database={testInfo} />
                </div>
            )}

            {structure.comment?.changed && (
                <section className="dv-section">
                    <header className="dv-section-head">
                        <h3 className="dv-section-title">表注释</h3>
                        <span className="dv-section-count">1 处</span>
                    </header>
                    <article className="dv-change dv-tone--mod">
                        <header className="dv-change-head">
                            <span className="dv-change-name">表注释</span>
                            <ChangeTag change="modified" />
                        </header>
                        <div className="dv-change-body">
                            <div className="dv-field-rows">
                                <div className="dv-field-row">
                                    <span className="dv-field-label">注释</span>
                                    <span className="dv-field-cell dv-field-cell--dev">
                                        <DisplayValue value={structure.comment.dev} />
                                    </span>
                                    <span className="dv-field-cell dv-field-cell--test">
                                        <DisplayValue value={structure.comment.test} />
                                    </span>
                                </div>
                            </div>
                        </div>
                    </article>
                </section>
            )}

            <StructureGroup title="字段" changes={structure.columns} entries={columnEntries} />
            <StructureGroup title="索引" changes={structure.indexes} entries={indexEntries} />
            <StructureGroup title="外键" changes={structure.foreignKeys} entries={foreignKeyEntries} />

            {!hasChanges && <EmptyState title="此表结构无差异" hint="字段、索引与外键均与 dev 一致" />}

            {structure.comparedItems.length > 0 && (
                <div className="dv-footnote">
                    本次对比项：
                    {structure.comparedItems.map((item) => STRUCTURE_ITEM_LABEL[item] ?? item).join('、')}
                </div>
            )}
        </div>
    )
}
