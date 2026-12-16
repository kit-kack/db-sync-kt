import type { DynamicTableItem, Generate } from '@/utils/scene/configuration-def'
import { ScrollArea, Stack } from '@mantine/core'
import { useAtom } from 'jotai'
import { forwardRef, useImperativeHandle, useMemo } from 'react'
import { $nowRuntimeConf } from '@/store/scene'
import { showModal } from '@/utils/showModal'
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

/**
 * 配置工作台：
 * 左侧只放全局选项，右侧用紧凑表格直接呈现每张表的「结构 / 数据 / 规则 / 忽略」，
 * 支持搜索、分组/状态筛选与批量勾选，避免逐张卡片的长列表。
 */
export const WorkbenchEditor = forwardRef<WorkbenchEditorRef>(function WorkbenchEditor(_, ref) {
    const [runtimeConf, setRuntimeConf] = useAtom($nowRuntimeConf)
    const { tableList, tableListLoading, refreshTableList } = useFetchTableList()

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

    function updateDynamicTableItem(tableName: string, property: Partial<DynamicTableItem>) {
        const dynamicMap = runtimeConf.dynamic || {}
        setRuntimeConf({
            ...runtimeConf,
            dynamic: {
                ...dynamicMap,
                [tableName]: { ...dynamicMap[tableName], ...property },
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
            dynamicMap[tableName] = { ...dynamicMap[tableName], ...property }
        }
        setRuntimeConf({
            ...runtimeConf,
            dynamic: dynamicMap,
        })
    }

    function handleRemoveTable(tableName: string) {
        const dynamicMap = runtimeConf.dynamic || {}
        const { [tableName]: _, ...rest } = dynamicMap
        setRuntimeConf({
            ...runtimeConf,
            dynamic: rest,
        })
    }

    function handleEditConf(tableName: string) {
        const initialConf = runtimeConf.dynamic?.[tableName]?.conf || {}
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
        const dbTableMap = new Map(tableList.map((table) => [table.tableName, table.tableComment]))
        const allTableNames = new Set<string>(dbTableMap.keys())
        for (const tableName of Object.keys(dynamicMap)) {
            allTableNames.add(tableName)
        }
        const list = Array.from(allTableNames).map((tableName) => {
            const runtimeInfo = dynamicMap[tableName]
            const conf = runtimeInfo?.conf
            return {
                tableName,
                tableComment: dbTableMap.get(tableName),
                group: runtimeInfo?.group,
                structure: runtimeInfo?.structure,
                data: runtimeInfo?.data,
                disabled: runtimeInfo?.disabled,
                notInDb: !!runtimeInfo && !dbTableMap.has(tableName),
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
        <div style={{ display: 'flex', gap: 12, height: '100%', minHeight: 0 }}>
            <aside style={{ width: 320, flexShrink: 0, minHeight: 0 }}>
                <ScrollArea h="100%" type="auto" offsetScrollbars scrollbarSize={6}>
                    <Stack gap="sm" pr={6}>
                        <SyncStrategyCard
                            value={generate['table-data-sync'] === 'full' ? 'full' : 'diff'}
                            onChange={(value) => saveGenerateConf('table-data-sync', value)}
                        />
                        <GenerateOptionsCard generate={generate} onChange={saveGenerateConf} />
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
                />
            </div>
        </div>
    )
})

WorkbenchEditor.displayName = 'WorkbenchEditor'
