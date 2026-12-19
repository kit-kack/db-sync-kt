import { useState } from 'react'
import { RiErrorWarningLine } from '@remixicon/react'
import {
    DisplayValue,
    EmptyState,
    FULL_OVERWRITE_REASON,
    type DiffTone,
} from './primitives'
import type {
    DataDetailBucket,
    DataRowDetail,
    ModifiedRowDetail,
    TableDataDiff,
} from './types'

type Dimension = 'inserted' | 'modified' | 'deleted'

const DIMENSIONS: { key: Dimension; label: string; tone: DiffTone; hint: string }[] = [
    { key: 'inserted', label: '新增', tone: 'add', hint: 'dev 存在、test 不存在，将插入 test' },
    { key: 'modified', label: '更新', tone: 'mod', hint: '主键相同，列值不同' },
    { key: 'deleted', label: '删除', tone: 'del', hint: 'test 存在、dev 不存在，将从 test 删除' },
]

function bucketOf(data: TableDataDiff, key: Dimension): DataDetailBucket<unknown> {
    if (key === 'inserted') return data.inserted as DataDetailBucket<unknown>
    if (key === 'modified') return data.modified as DataDetailBucket<unknown>
    return data.deleted as DataDetailBucket<unknown>
}

function PrimaryKeys({ keys }: { keys: Record<string, string | null> }) {
    const entries = Object.entries(keys ?? {})
    if (entries.length === 0) return <span className="dv-pk-label">无主键信息</span>
    return (
        <div className="dv-pk">
            <span className="dv-pk-label">主键</span>
            <span className="dv-pk-items">
                {entries.map(([key, value]) => (
                    <span className="dv-pk-item" key={key}>
                        <span className="dv-pk-key">{key}</span>
                        <span className="dv-pk-eq">=</span>
                        <span className="dv-pk-val">
                            <DisplayValue value={value} />
                        </span>
                    </span>
                ))}
            </span>
        </div>
    )
}

function FullOverwriteView({ data }: { data: TableDataDiff }) {
    const rows = data.devRows ?? 0
    return (
        <div className="dv-stack">
            <div className="dv-notice dv-notice--warn">
                <RiErrorWarningLine size={15} />
                <span>{FULL_OVERWRITE_REASON[data.reason ?? ''] ?? data.reason ?? '全量覆盖'}</span>
            </div>
            <div className="dv-full-overwrite">
                <span className="dv-full-label">本次将写入 dev 端</span>
                <span className="dv-full-value">{rows}</span>
                <span className="dv-full-unit">行</span>
            </div>
            {rows === 0 && <div className="dv-footnote">dev 端没有符合条件的数据，测试端数据将被清空。</div>}
        </div>
    )
}

function InsertedOrDeletedRow({ row, tone }: { row: DataRowDetail; tone: DiffTone }) {
    const values = Object.entries(row.values ?? {})
    return (
        <article className={`dv-row dv-row--${tone}`}>
            <header className="dv-row-head">
                <PrimaryKeys keys={row.primaryKeys} />
                {row.truncated && <span className="dv-row-flag">部分值已截断</span>}
            </header>
            {values.length > 0 ? (
                <div className="dv-kv-grid">
                    {values.map(([key, value]) => (
                        <div className="dv-kv" key={key}>
                            <span className="dv-kv-label">{key}</span>
                            <span className="dv-kv-value">
                                <DisplayValue value={value} />
                            </span>
                        </div>
                    ))}
                </div>
            ) : (
                <div className="dv-row-empty">没有可展示的列值</div>
            )}
        </article>
    )
}

function ModifiedRow({ row }: { row: ModifiedRowDetail }) {
    const changes = row.changes ?? []
    return (
        <article className="dv-row dv-row--mod">
            <header className="dv-row-head">
                <PrimaryKeys keys={row.primaryKeys} />
                {row.truncated && <span className="dv-row-flag">部分值已截断</span>}
            </header>
            {changes.length === 0 ? (
                <div className="dv-row-empty">
                    {row.note === 'customCompare'
                        ? '自定义比较函数判定为不同，未提供列级明细'
                        : '没有列级明细'}
                </div>
            ) : (
                <div className="dv-diff-table">
                    <div className="dv-diff-thead">
                        <span>字段</span>
                        <span>dev（基准）</span>
                        <span>test（目标）</span>
                    </div>
                    {changes.map((change, index) => (
                        <div className="dv-diff-trow" key={`${change.column}:${index}`}>
                            <span className="dv-diff-col">{change.column}</span>
                            <span className="dv-diff-dev">
                                <DisplayValue value={change.dev} />
                            </span>
                            <span className="dv-diff-test">
                                <DisplayValue value={change.test} />
                            </span>
                        </div>
                    ))}
                </div>
            )}
        </article>
    )
}

function DimensionRows({
    data,
    dimension,
}: {
    data: TableDataDiff
    dimension: (typeof DIMENSIONS)[number]
}) {
    const bucket = bucketOf(data, dimension.key)
    if (bucket.total === 0) {
        return <EmptyState title={`没有${dimension.label}的数据`} hint={dimension.hint} />
    }
    const shown = bucket.rows.length
    return (
        <div className="dv-rows">
            <div className="dv-rows-head">
                <div className="dv-rows-summary">
                    <span className="dv-rows-count">
                        {dimension.label} <strong>{bucket.total}</strong> 条
                    </span>
                    <span className="dv-rows-hint">{dimension.hint}</span>
                </div>
                {bucket.truncated && (
                    <div className="dv-notice dv-notice--warn dv-notice--inline">
                        <span>
                            {shown === 0
                                ? `按配置仅统计数量，共 ${bucket.total} 条`
                                : `仅展示前 ${shown} 条，共 ${bucket.total} 条`}
                        </span>
                    </div>
                )}
            </div>
            <div className="dv-row-list">
                {dimension.key === 'modified'
                    ? (bucket.rows as ModifiedRowDetail[]).map((row, index) => (
                          <ModifiedRow key={index} row={row} />
                      ))
                    : (bucket.rows as DataRowDetail[]).map((row, index) => (
                          <InsertedOrDeletedRow key={index} row={row} tone={dimension.tone} />
                      ))}
            </div>
        </div>
    )
}

export function DataDiffView({ data }: { data: TableDataDiff }) {
    const initial =
        DIMENSIONS.find((d) => bucketOf(data, d.key).total > 0)?.key ?? 'inserted'
    const [selected, setSelected] = useState<Dimension>(initial)

    if (data.mode === 'fullOverwrite') {
        return <FullOverwriteView data={data} />
    }

    const dimension = DIMENSIONS.find((d) => d.key === selected) ?? DIMENSIONS[0]
    const hasAnyRow =
        data.inserted.total > 0 || data.modified.total > 0 || data.deleted.total > 0

    return (
        <div className="dv-stack">
            <div className="dv-data-toolbar">
                <div className="dv-dim-tabs" role="tablist" aria-label="数据差异维度">
                    {DIMENSIONS.map((dim) => {
                        const total = bucketOf(data, dim.key).total
                        return (
                            <button
                                key={dim.key}
                                type="button"
                                role="tab"
                                aria-selected={selected === dim.key}
                                className={`dv-dim-tab dv-dim-tab--${dim.tone} ${
                                    selected === dim.key ? 'is-active' : ''
                                } ${total === 0 ? 'is-zero' : ''}`}
                                onClick={() => setSelected(dim.key)}
                            >
                                <span className="dv-dim-dot" />
                                <span className="dv-dim-label">{dim.label}</span>
                                <span className="dv-dim-count">{total}</span>
                                <span className="dv-dim-unit">条</span>
                            </button>
                        )
                    })}
                </div>
                <div className="dv-data-meta">
                    {typeof data.devRows === 'number' && <span>dev {data.devRows} 行</span>}
                    {typeof data.testRows === 'number' && <span>test {data.testRows} 行</span>}
                </div>
            </div>

            {data.ignoredColumns.length > 0 && (
                <div className="dv-footnote">忽略列：{data.ignoredColumns.join('、')}</div>
            )}

            {hasAnyRow ? (
                <DimensionRows data={data} dimension={dimension} />
            ) : (
                <EmptyState title="数据无差异" hint="按当前规则参与对比的行完全一致" />
            )}
        </div>
    )
}
