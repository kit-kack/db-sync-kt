import { DiffEditor } from '@monaco-editor/react'
import {
    ChangeTag,
    EnvLegendItem,
    OBJECT_KIND_LABEL,
    OBJECT_POLICY_LABEL,
} from './primitives'
import type { Database } from '@/store/scene'
import type { CustomHandledInfo, ObjectDiff } from './types'

export function ObjectDetail({
    object,
    dark,
    devInfo,
    testInfo,
}: {
    object: ObjectDiff
    dark: boolean
    devInfo?: Database
    testInfo?: Database
}) {
    const isModified = object.change === 'modified'
    const code = object.dev ?? object.test ?? ''
    const kindLabel = OBJECT_KIND_LABEL[object.kind] ?? object.kind
    return (
        <div className="dv-object">
            <header className="dv-object-head">
                <div className="dv-object-title">
                    <h3 className="dv-object-name">{object.name}</h3>
                    <span className="dv-object-meta">
                        {kindLabel}
                        {object.tableName ? ` · 表 ${object.tableName}` : ''}
                    </span>
                </div>
                <ChangeTag change={object.change} />
            </header>

            {object.reasons.length > 0 && (
                <ul className="dv-reasons">
                    {object.reasons.map((reason, index) => (
                        <li key={index}>{reason}</li>
                    ))}
                </ul>
            )}

            {object.policy && (
                <div className="dv-notice dv-notice--muted">
                    <span>策略：{OBJECT_POLICY_LABEL[object.policy] ?? object.policy}</span>
                </div>
            )}

            {isModified && (object.dev || object.test) ? (
                <div className="dv-code-block">
                    <div className="dv-code-head">
                        <span className="dv-code-caption">定义文本对比</span>
                        <div className="dv-legend">
                            <EnvLegendItem tone="dev" label="dev（基准）" database={devInfo} />
                            <EnvLegendItem tone="test" label="test（目标）" database={testInfo} />
                        </div>
                    </div>
                    <div className="dv-code-frame">
                        <DiffEditor
                            height="420px"
                            language="sql"
                            original={object.test ?? ''}
                            modified={object.dev ?? ''}
                            theme={dark ? 'vs-dark' : 'light'}
                            options={{
                                readOnly: true,
                                minimap: { enabled: false },
                                scrollBeyondLastLine: false,
                                automaticLayout: true,
                                renderSideBySide: true,
                                fontSize: 12,
                                lineNumbers: 'on',
                            }}
                        />
                    </div>
                </div>
            ) : (
                code && (
                    <div className="dv-code-block">
                        <div className="dv-code-head">
                            <span className="dv-code-caption">
                                {object.dev ? 'dev（基准）定义' : 'test（目标）定义'}
                            </span>
                        </div>
                        <pre className="dv-code">{code}</pre>
                    </div>
                )
            )}
        </div>
    )
}

export function CustomHandledList({ items }: { items: CustomHandledInfo[] }) {
    if (items.length === 0) return null
    return (
        <section className="dv-section dv-custom-section">
            <header className="dv-section-head">
                <h3 className="dv-section-title">自定义生成（未参与结构化对比）</h3>
                <span className="dv-section-count">{items.length} 处</span>
            </header>
            <p className="dv-section-desc">
                以下表/环节由拦截器脚本生成 SQL，差异内容请查看对应的 SQL 文件。
            </p>
            <div className="dv-custom-list">
                {items.map((item, index) => (
                    <div className="dv-custom-item" key={`${item.table}:${item.phase}:${index}`}>
                        <span className="dv-custom-table">{item.table}</span>
                        <span className="dv-custom-phase">{item.phase}</span>
                        <span className="dv-custom-interceptor">{item.interceptor}</span>
                    </div>
                ))}
            </div>
        </section>
    )
}
