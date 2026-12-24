import type {
    DynamicTableItem,
    Generate,
    TypeMappingConfig,
} from '@/utils/scene/configuration-def'
import { ScrollArea, Stack } from '@mantine/core'
import { useAtom } from 'jotai'
import { forwardRef, useEffect, useImperativeHandle, useMemo } from 'react'
import { $nowRuntimeConf } from '@/store/scene'
import { showModal } from '@/utils/showModal'
import {
    findDynamicTableItem,
    removeDynamicTableItem,
    resolveDynamicTableKey,
} from '@/utils/scene/table-name'
import { TableConfModal } from '../components/TableConfModal'
import { useFetchTableList } from '../hooks/useFetchTableList'
import { GenerateOptionsCard, SyncStrategyCard } from './GenerateOptions'
import { ScopeTablePanel, type ScopeRow } from './ScopeTablePanel'

export interface WorkbenchEditorRef {
    /** 刷新开发库表清单 */
    refreshTableList: () => void
    /** 表清单是否正在加载 */
    loading: boolean
}

export interface WorkbenchEditorProps {
    onLoadingChange?: (loading: boolean) => void
}

/**
 * 配置工作台：
 * 左侧只放全局选项，右侧用紧凑表格直接呈现每张表的「结构 / 数据 / 规则 / 忽略」，
 * 支持搜索、分组/状态筛选与批量勾选，避免逐张卡片的长列表。
 */
export const WorkbenchEditor = forwardRef<WorkbenchEditorRef, WorkbenchEditorProps>(
    function WorkbenchEditor({ onLoadingChange }, ref) {
    const [runtimeConf, setRuntimeConf] = useAtom($nowRuntimeConf)
    const { tableList, tableListLoading, refreshTableList } = useFetchTableList()

    useEffect(() => {
        onLoadingChange?.(tableListLoading)
    }, [tableListLoading, onLoadingChange])

    useImperativeHandle(ref, () => ({
        refreshTableList,
        loading: tableListLoading,
    }))

    const generate: Generate = runtimeConf.generate || {}
    const structureAutoCheck = generate['structure-auto-check'] || false

    function saveGenerateConf<K extends keyof Generate>(key: K, value: Generate[K]) {
        setRuntimeConf({
            ...runtimeConf,
            generate: {
                ...runtimeConf.generate,
                [key]: value,
            },
        })
    }

    function saveTypeMapping(typeMapping: TypeMappingConfig | undefined) {
        const next = { ...runtimeConf }
        if (typeMapping === undefined) {
            delete next['type-mapping']
        } else {
            next['type-mapping'] = typeMapping
        }
        setRuntimeConf(next)
    }

    function updateDynamicTableItem(tableName: string, property: Partial<DynamicTableItem>) {
        const dynamicMap = runtimeConf.dynamic || {}
        const key = resolveDynamicTableKey(dynamicMap, tableName)
        setRuntimeConf({
            ...runtimeConf,
            dynamic: {
                ...dynamicMap,
                [key]: { ...dynamicMap[key], ...property },
            },
        })
    }

    function updateDynamicTableItems(
        tableNames: string[],
        property: Partial<DynamicTableItem>,
    ) {
        if (tableNames.length === 0) return
        const dynamicMap = { ...(runtimeConf.dynamic || {}) }
        for (const tableName of tableNames) {
            const key = resolveDynamicTableKey(dynamicMap, tableName)
            dynamicMap[key] = { ...dynamicMap[key], ...property }
        }
        setRuntimeConf({
            ...runtimeConf,
            dynamic: dynamicMap,
        })
    }

    function handleRemoveTable(tableName: string) {
        setRuntimeConf({
            ...runtimeConf,
            dynamic: removeDynamicTableItem(runtimeConf.dynamic, tableName),
        })
    }

    function handleEditConf(tableName: string) {
        const initialConf = findDynamicTableItem(runtimeConf.dynamic, tableName)?.conf || {}
        showModal((options) => ({
            title: `规则配置：${tableName}`,
            size: 'max(50vw, 600px)',
            children: (
                <TableConfModal
                    tableName={tableName}
                    initialConf={initialConf}
                    onSave={(conf) => {
                        updateDynamicTableItem(tableName, { conf })
                    }}
                    doClose={options.doClose}
                />
            ),
        }))
    }

    const rows = useMemo<ScopeRow[]>(() => {
        const dynamicMap = runtimeConf.dynamic || {}
        // 表名忽略大小写匹配：数据库返回的表名（如 Oracle 为大写）与配置中的小写表名视为同一张表
        const runtimeMap = new Map<string, { key: string; info: DynamicTableItem }>()
        for (const [key, info] of Object.entries(dynamicMap)) {
            const lower = key.toLowerCase()
            const existing = runtimeMap.get(lower)
            if (!existing || key === lower) {
                runtimeMap.set(lower, { key, info })
            }
        }
        const dbTableMap = new Map(
            tableList.map((table) => [table.tableName.toLowerCase(), table] as const),
        )
        const allTableKeys = new Set<string>([...dbTableMap.keys(), ...runtimeMap.keys()])
        const list = Array.from(allTableKeys).map((lower) => {
            const dbTable = dbTableMap.get(lower)
            const runtimeEntry = runtimeMap.get(lower)
            const runtimeInfo = runtimeEntry?.info
            const conf = runtimeInfo?.conf
            return {
                tableName: dbTable?.tableName ?? runtimeEntry?.key ?? lower,
                tableComment: dbTable?.tableComment,
                group: runtimeInfo?.group,
                structure: runtimeInfo?.structure,
                data: runtimeInfo?.data,
                disabled: runtimeInfo?.disabled,
                notInDb: !!runtimeInfo && !dbTable,
                confCount: conf && typeof conf === 'object' ? Object.keys(conf).length : 0,
            }
        })
        // 已纳入同步的表排前面，未配置的其次，已忽略的沉底，便于快速定位
        const rank = (row: ScopeRow) => {
            if (row.disabled) return 2
            if (structureAutoCheck || row.structure || row.data) return 0
            return 1
        }
        list.sort((a, b) => {
            const diff = rank(a) - rank(b)
            if (diff !== 0) return diff
            return a.tableName.localeCompare(b.tableName)
        })
        return list
    }, [tableList, runtimeConf.dynamic, structureAutoCheck])

    return (
        <div className="flex h-full min-h-0 flex-col gap-3 min-[1100px]:flex-row">
            <aside
                className="max-h-[42vh] w-full min-[1100px]:max-h-none min-[1100px]:w-[clamp(252px,17vw,320px)]"
                style={{
                    display: 'flex',
                    flexDirection: 'column',
                    flexShrink: 0,
                    minHeight: 0,
                    border: '1px solid var(--mantine-color-default-border)',
                    borderRadius: 'var(--mantine-radius-md)',
                    backgroundColor: 'var(--mantine-color-body)',
                    overflow: 'hidden',
                }}
            >
                <ScrollArea h="100%" type="always" offsetScrollbars scrollbarSize={6}>
                    <Stack gap="sm" p="sm" pr={8}>
                        <SyncStrategyCard
                            value={generate['table-data-sync'] === 'full' ? 'full' : 'diff'}
                            onChange={(value) => saveGenerateConf('table-data-sync', value)}
                        />
                        <GenerateOptionsCard
                            generate={generate}
                            onChange={saveGenerateConf}
                            typeMapping={runtimeConf['type-mapping']}
                            onTypeMappingChange={saveTypeMapping}
                        />
                    </Stack>
                </ScrollArea>
            </aside>
            <div style={{ flex: 1, minWidth: 0, minHeight: 0 }}>
                <ScopeTablePanel
                    rows={rows}
                    structureAutoCheck={structureAutoCheck}
                    onUpdateItem={updateDynamicTableItem}
                    onBulkUpdate={updateDynamicTableItems}
                    onEditConf={handleEditConf}
                    onRemoveTable={handleRemoveTable}
                    refreshing={tableListLoading}
                    onRefresh={refreshTableList}
                />
            </div>
        </div>
    )
})

WorkbenchEditor.displayName = 'WorkbenchEditor'
