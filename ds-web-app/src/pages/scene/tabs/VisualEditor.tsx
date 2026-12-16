import type { DynamicTableItem, Generate } from '@/utils/scene/configuration-def'
import {
    ActionIcon,
    Button,
    Card,
    Center,
    Checkbox,
    Group,
    MultiSelect,
    NumberInput,
    ScrollArea,
    SegmentedControl,
    Select,
    Stack,
    TagsInput,
    Text,
    TextInput,
    ThemeIcon,
} from '@mantine/core'
import {
    RiCheckLine,
    RiCloseLine,
    RiEyeLine,
    RiEyeOffLine,
    RiSendToBack,
    RiSwap2Fill,
} from '@remixicon/react'
import { useAtom, useAtomValue } from 'jotai'
import { forwardRef, useEffect, useImperativeHandle, useMemo, useRef, useState } from 'react'
import { $nowRuntimeConf } from '@/store/scene'
import { $theme } from '@/store/ui'
import { showModal } from '@/utils/showModal'
import { useFetchTableList } from '../hooks/useFetchTableList'
import { TableConfModal } from '../components/TableConfModal'
import { GroupSelectionMode, useGroupSelection } from '../hooks/useGroupSelection'
import { GroupedTableList } from '../components/GroupedTableList'

// 对应后端 generate.structure-diff-items，多个项用英文逗号拼接
const STRUCTURE_DIFF_ITEM_OPTIONS = [
    { value: 'basic', label: '基本表结构' },
    { value: 'index', label: '索引' },
    { value: 'foreignIndex', label: '外键' },
    { value: 'function', label: '函数' },
    { value: 'procedure', label: '存储过程' },
    { value: 'trigger', label: '触发器' },
    { value: 'view', label: '视图' },
    { value: 'sequence', label: '序列' },
]
// 与后端 StructureDiffItem.DEFAULT 一致：未配置时只对比这三项，其余需显式开启
const DEFAULT_STRUCTURE_DIFF_ITEMS = ['basic', 'index', 'foreignIndex']

// 未配置或留空时使用后端默认对比项
function parseStructureDiffItems(value?: string): string[] {
    const items = (value ?? '')
        .split(',')
        .map((item) => item.trim())
        .filter(Boolean)
    return items.length === 0 ? DEFAULT_STRUCTURE_DIFF_ITEMS : items
}

const PRESET_SYNC_WAY_LIST = [
    {
        value: 'diff',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="transparent" color="green">
                    <RiSwap2Fill size={16} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">增量同步</Text>
            </Center>
        ),
    },

    {
        value: 'full',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="transparent" color="orange">
                    <RiSendToBack size={16} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">全量同步</Text>
            </Center>
        ),
    },
]

interface GroupNameModalProps {
    doClose: () => void
    onConfirm: (groupName: string) => void
}

function GroupNameModal({ doClose, onConfirm }: GroupNameModalProps) {
    const [groupName, setGroupName] = useState('')
    const trimmed = groupName.trim()
    const canConfirm = trimmed.length > 0

    return (
        <Stack>
            <TextInput
                label="分组名称"
                placeholder="请输入分组名称，可输入已有分组名进行合并"
                value={groupName}
                onChange={(e) => setGroupName(e.currentTarget.value)}
                autoFocus
                onKeyDown={(e) => {
                    if (e.key === 'Enter' && canConfirm) {
                        e.preventDefault()
                        onConfirm(trimmed)
                    }
                }}
            />
            <Group justify="flex-end">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button disabled={!canConfirm} onClick={() => onConfirm(trimmed)}>
                    确认
                </Button>
            </Group>
        </Stack>
    )
}

export interface VisualEditorRef {
    /** 刷新文件列表 */
    refreshTableList: () => void
    /** 表列表是否正在加载 */
    loading: boolean
}

export interface VisualEditorProps {
    onLoadingChange?: (loading: boolean) => void
}

/**
 * 可视化编辑器
 */
export const VisualEditor = forwardRef<VisualEditorRef, VisualEditorProps>(
    ({ onLoadingChange }, ref) => {
        const [runtimeConf, setRuntimeConf] = useAtom($nowRuntimeConf)
        const { tableList, tableListLoading, refreshTableList } = useFetchTableList()
        const theme = useAtomValue($theme)

        useEffect(() => {
            onLoadingChange?.(tableListLoading)
        }, [tableListLoading, onLoadingChange])

        // function toggleTableItemDisabled(tableName: string) {
        //     const existing = data.find((item) => item.tableName === tableName)
        //     if (existing) {
        //         existing.disabled = !existing.disabled
        //     }
        // }
        // 暴露刷新方法给父组件
        useImperativeHandle(ref, () => ({
            refreshTableList,
            loading: tableListLoading,
        }))

        function getGenerateConf<K extends keyof Generate>(key: K): Generate[K] {
            return runtimeConf.generate?.[key]
        }

        function saveGenerateConf<K extends keyof Generate>(key: K, value: any) {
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
            const item = dynamicMap[tableName]
            setRuntimeConf({
                ...runtimeConf,
                dynamic: { ...dynamicMap, [tableName]: { ...item, ...property } },
            })
        }

        function updateDynamicTableItemBatch(batchMap: Record<string, Partial<DynamicTableItem>>) {
            let dynamicMap = runtimeConf.dynamic || {}
            for (const [tableName, property] of Object.entries(batchMap)) {
                dynamicMap[tableName] = { ...dynamicMap[tableName], ...property }
            }
            setRuntimeConf({
                ...runtimeConf,
                dynamic: { ...dynamicMap },
            })
        }

        const [collapsed, setCollapsed] = useState(true)
        const [hovered, setHovered] = useState(false)
        const fixedOrderRef = useRef<string[]>([])
        const [filterMode, setFilterMode] = useState(false)
        const [filterRegex, setFilterRegex] = useState('')
        const [appliedFilter, setAppliedFilter] = useState('')
        const filterInputRef = useRef<HTMLInputElement>(null)

        const {
            mode,
            selectedTableNames,
            enterSelection,
            toggleSelection,
            exitSelection,
            confirmGroup,
        } = useGroupSelection({
            onApplyGroup: (groupName, tableNames) => {
                console.log('Apply group', groupName, tableNames)
                updateDynamicTableItemBatch(
                    Object.fromEntries(
                        tableNames.map((tableName) => [tableName, { group: groupName }]),
                    ),
                )

                exitSelection()
            },
        })

        useEffect(() => {
            function handleKeyDown(e: KeyboardEvent) {
                if (mode !== GroupSelectionMode.SELECTING) return
                if (e.key === 'Escape') {
                    e.preventDefault()
                    exitSelection()
                } else if (e.key === 'Enter') {
                    e.preventDefault()
                    if (selectedTableNames.size === 0) return
                    showModal((options) => ({
                        title: '输入分组名称',
                        children: (
                            <GroupNameModal
                                doClose={options.doClose}
                                onConfirm={(groupName) => {
                                    confirmGroup(groupName)
                                    options.doClose()
                                }}
                            />
                        ),
                    }))
                }
            }

            window.addEventListener('keydown', handleKeyDown)
            return () => window.removeEventListener('keydown', handleKeyDown)
        }, [mode, selectedTableNames, exitSelection, confirmGroup])

        useEffect(() => {
            function handleFilterKeyDown(e: KeyboardEvent) {
                if (e.key === 'Escape') {
                    if (filterMode) {
                        e.preventDefault()
                        setFilterMode(false)
                        setFilterRegex('')
                        setAppliedFilter('')
                    }
                    return
                }
                if (e.altKey && e.key.toLowerCase() === 'f') {
                    e.preventDefault()
                    if (collapsed) {
                        setFilterMode((prev) => {
                            if (!prev) {
                                setTimeout(() => filterInputRef.current?.focus(), 50)
                            }
                            return !prev
                        })
                    }
                }
            }

            window.addEventListener('keydown', handleFilterKeyDown)
            return () => window.removeEventListener('keydown', handleFilterKeyDown)
        }, [collapsed, filterMode])

        function handleEditConf(tableName: string) {
            const initialConf = runtimeConf.dynamic?.[tableName]?.conf || {}

            showModal((options) => ({
                title: `配置: ${tableName}`,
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

        function handleRemoveTable(tableName: string) {
            const dynamicMap = runtimeConf.dynamic || {}
            const { [tableName]: _, ...rest } = dynamicMap
            setRuntimeConf({
                ...runtimeConf,
                dynamic: rest,
            })
        }

        function handleCheckAllByRegex(type: 'structure' | 'data') {
            if (!filterRegex.trim()) return
            try {
                const regex = new RegExp(filterRegex, 'i')
                const updates: Record<string, Partial<DynamicTableItem>> = {}
                for (const col of columns) {
                    if (col.disabled) continue
                    if (regex.test(col.tableName)) {
                        updates[col.tableName] = { [type]: true }
                    }
                }
                if (Object.keys(updates).length > 0) {
                    updateDynamicTableItemBatch(updates)
                }
            } catch {
                // invalid regex, ignore
            }
        }

        function handleUncheckAllByRegex(type: 'structure' | 'data') {
            if (!filterRegex.trim()) return
            try {
                const regex = new RegExp(filterRegex, 'i')
                const updates: Record<string, Partial<DynamicTableItem>> = {}
                for (const col of columns) {
                    if (col.disabled) continue
                    if (regex.test(col.tableName)) {
                        updates[col.tableName] = { [type]: false }
                    }
                }
                if (Object.keys(updates).length > 0) {
                    updateDynamicTableItemBatch(updates)
                }
            } catch {
                // invalid regex, ignore
            }
        }

        function handleTableSelect(tableName: string, e: React.MouseEvent) {
            if (e.ctrlKey && e.altKey) {
                e.preventDefault()
                e.stopPropagation()
                if (mode === GroupSelectionMode.IDLE) {
                    enterSelection(tableName)
                } else {
                    toggleSelection(tableName)
                }
                return
            }
            if (mode === GroupSelectionMode.SELECTING) {
                toggleSelection(tableName)
            }
        }

        const structureAutoCheck = getGenerateConf('structure-auto-check') || false

        const columns = useMemo(() => {
            const runtimeMap = new Map(Object.entries(runtimeConf.dynamic || {}))

            const dbTableMap = new Map(tableList.map((t) => [t.tableName, t.tableComment]))
            const allTableNames = new Set<string>(dbTableMap.keys())

            runtimeMap.forEach((_, tableName) => allTableNames.add(tableName))

            const list = Array.from(allTableNames).map((tableName) => {
                const runtimeInfo = runtimeMap.get(tableName)
                const hasRuntimeInfo = !!runtimeInfo

                return {
                    ...runtimeInfo,
                    tableName,
                    tableComment: dbTableMap.get(tableName),
                    notInDb: hasRuntimeInfo && !dbTableMap.has(tableName),
                }
            })

            if (fixedOrderRef.current.length === 0 && list.length > 0) {
                list.sort((a, b) => {
                    const scopeA = a.disabled ? 1 : a.structure || a.data ? 2 : 0
                    const scopeB = b.disabled ? 1 : b.structure || b.data ? 2 : 0
                    if (scopeA !== scopeB) return scopeB - scopeA
                    return a.tableName.localeCompare(b.tableName)
                })
                fixedOrderRef.current = list.map((item) => item.tableName)
            } else if (fixedOrderRef.current.length > 0) {
                const orderMap = new Map(fixedOrderRef.current.map((name, i) => [name, i]))
                list.sort((a, b) => {
                    const idxA = orderMap.get(a.tableName) ?? Infinity
                    const idxB = orderMap.get(b.tableName) ?? Infinity
                    return idxA - idxB
                })
            }
            return list
        }, [tableList, runtimeConf.dynamic])

        const filteredColumns = useMemo(() => {
            if (!appliedFilter.trim()) return columns
            try {
                const regex = new RegExp(appliedFilter, 'i')
                return columns.filter((col) => regex.test(col.tableName))
            } catch {
                return columns
            }
        }, [columns, appliedFilter])

        const matchedColumns = useMemo(() => {
            if (!appliedFilter.trim()) return []
            try {
                const regex = new RegExp(appliedFilter, 'i')
                return columns.filter((col) => !col.disabled && regex.test(col.tableName))
            } catch {
                return []
            }
        }, [columns, appliedFilter])

        const structureAllChecked = useMemo(() => {
            if (matchedColumns.length === 0) return false
            return matchedColumns.every((col) => col.structure)
        }, [matchedColumns])

        const dataAllChecked = useMemo(() => {
            if (matchedColumns.length === 0) return false
            return matchedColumns.every((col) => col.data)
        }, [matchedColumns])
        return (
            <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
                <Card
                    withBorder
                    p="xs"
                    mb="md"
                    shadow="xs"
                    onMouseEnter={() => setHovered(true)}
                    onMouseLeave={() => {
                        setHovered(false)
                    }}
                    style={{
                        position: 'relative',
                        transition: 'all 0.35s cubic-bezier(0.4, 0, 0.2, 1)',
                        backgroundColor:
                            theme === 'dark' ? 'rgba(0, 0, 0, 0.15)' : 'rgba(255, 255, 255, 0.45)',
                        backdropFilter: 'blur(12px) saturate(180%)',
                        WebkitBackdropFilter: 'blur(12px) saturate(180%)',
                        overflow: 'hidden',
                    }}
                >
                    <Stack
                        gap={collapsed ? 0 : 'md'}
                        align="stretch"
                        style={{ transition: 'gap 0.35s cubic-bezier(0.4, 0, 0.2, 1)' }}
                    >
                        {!filterMode && (
                            <ActionIcon
                                variant="subtle"
                                size="md"
                                onClick={() => setCollapsed(!collapsed)}
                                style={{
                                    position: 'absolute',
                                    right: 16,
                                    top: collapsed ? '50%' : '28px',
                                    transform: `translateY(-50%) ${hovered ? 'scale(1)' : 'scale(0.8)'}`,
                                    opacity: hovered ? 1 : 0,
                                    transition: 'opacity 0.3s ease, transform 0.3s ease',
                                    pointerEvents: hovered ? 'auto' : 'none',
                                }}
                            >
                                {collapsed ? (
                                    <RiEyeLine size={18} color="var(--ai-color)" />
                                ) : (
                                    <RiEyeOffLine size={18} color="var(--ai-color)" />
                                )}
                            </ActionIcon>
                        )}
                        <Group
                            grow={!collapsed}
                            style={{ transition: 'all 0.35s cubic-bezier(0.4, 0, 0.2, 1)' }}
                        >
                            {collapsed && (
                                <SegmentedControl
                                    data={PRESET_SYNC_WAY_LIST}
                                    withItemsBorders={false}
                                    classNames={{
                                        indicator:
                                            getGenerateConf('table-data-sync') === 'full'
                                                ? 'bg-[var(--mantine-color-orange-light)]!'
                                                : 'bg-[var(--mantine-color-green-light)]!',
                                    }}
                                    value={getGenerateConf('table-data-sync') || 'diff'}
                                    onChange={(value) => {
                                        saveGenerateConf('table-data-sync', value)
                                    }}
                                />
                            )}

                            {collapsed && filterMode && (
                                <TextInput
                                    ref={filterInputRef}
                                    size="xs"
                                    placeholder="输入正则筛选表名，按Enter键筛选，按Esc键取消操作"
                                    value={filterRegex}
                                    onChange={(e) => setFilterRegex(e.currentTarget.value)}
                                    onKeyDown={(e) => {
                                        if (e.key === 'Enter') {
                                            setAppliedFilter(filterRegex)
                                        }
                                    }}
                                    style={{ flex: 1 }}
                                    variant="unstyled"
                                    styles={{
                                        input: { paddingRight: 0 },
                                        section: { justifyContent: 'flex-end' },
                                    }}
                                    rightSectionWidth={
                                        appliedFilter.trim() ? (structureAutoCheck ? 100 : 200) : 8
                                    }
                                    rightSection={
                                        appliedFilter.trim() && (
                                            <Group
                                                gap={4}
                                                wrap="nowrap"
                                                pr={4}
                                                justify="flex-end"
                                                h="100%"
                                            >
                                                <Button
                                                    size="compact-xs"
                                                    variant="light"
                                                    color="green"
                                                    leftSection={
                                                        dataAllChecked ? (
                                                            <RiCloseLine
                                                                size={14}
                                                                color="var(--button-color)"
                                                            />
                                                        ) : (
                                                            <RiCheckLine
                                                                size={14}
                                                                color="var(--button-color)"
                                                            />
                                                        )
                                                    }
                                                    onClick={() =>
                                                        dataAllChecked
                                                            ? handleUncheckAllByRegex('data')
                                                            : handleCheckAllByRegex('data')
                                                    }
                                                >
                                                    {dataAllChecked
                                                        ? '取消勾选数据'
                                                        : '一键勾选数据'}
                                                </Button>
                                                {!structureAutoCheck && (
                                                    <Button
                                                        size="compact-xs"
                                                        variant="light"
                                                        color="blue"
                                                        leftSection={
                                                            structureAllChecked ? (
                                                                <RiCloseLine
                                                                    size={14}
                                                                    color="var(--button-color)"
                                                                />
                                                            ) : (
                                                                <RiCheckLine
                                                                    size={14}
                                                                    color="var(--button-color)"
                                                                />
                                                            )
                                                        }
                                                        onClick={() =>
                                                            structureAllChecked
                                                                ? handleUncheckAllByRegex(
                                                                      'structure',
                                                                  )
                                                                : handleCheckAllByRegex('structure')
                                                        }
                                                    >
                                                        {structureAllChecked
                                                            ? '取消勾选结构'
                                                            : '一键勾选结构'}
                                                    </Button>
                                                )}
                                            </Group>
                                        )
                                    }
                                />
                            )}

                            {collapsed &&
                                !filterMode &&
                                (() => {
                                    if (mode === GroupSelectionMode.SELECTING) {
                                        return (
                                            <div>
                                                <Text>按Enter键确认分组, 按Esc键取消操作</Text>
                                            </div>
                                        )
                                    }
                                    const dataCount = columns.filter((c) => c.data).length
                                    const structCount = columns.filter((c) => c.structure).length
                                    if (dataCount === 0 && structCount === 0) return null
                                    const parts: string[] = []
                                    if (dataCount > 0) parts.push(`${dataCount}条表数据`)
                                    if (structCount > 0) parts.push(`${structCount}条表结构`)
                                    return (
                                        <div>
                                            <Text>{parts.join('、')}</Text>
                                        </div>
                                    )
                                })()}

                            {!collapsed && (
                                <>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Checkbox
                                            label="包含schema"
                                            checked={getGenerateConf('include-schema') || false}
                                            onChange={(e) => {
                                                saveGenerateConf('include-schema', e.target.checked)
                                            }}
                                        />
                                    </div>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Checkbox
                                            label="SQL文件拆分"
                                            checked={getGenerateConf('sql-file-split') || false}
                                            onChange={(e) => {
                                                saveGenerateConf('sql-file-split', e.target.checked)
                                            }}
                                        />
                                    </div>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Checkbox
                                            label="结构自动检测"
                                            checked={
                                                getGenerateConf('structure-auto-check') || false
                                            }
                                            onChange={(e) => {
                                                saveGenerateConf(
                                                    'structure-auto-check',
                                                    e.target.checked,
                                                )
                                            }}
                                        />
                                    </div>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Checkbox
                                            label="字段名忽略大小写"
                                            checked={
                                                getGenerateConf('column-name-ignore-case') !== false
                                            }
                                            onChange={(e) => {
                                                saveGenerateConf(
                                                    'column-name-ignore-case',
                                                    e.target.checked,
                                                )
                                            }}
                                        />
                                    </div>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Checkbox
                                            label="生成对象删除语句"
                                            checked={
                                                getGenerateConf('structure-diff-drop') || false
                                            }
                                            onChange={(e) => {
                                                saveGenerateConf(
                                                    'structure-diff-drop',
                                                    e.target.checked,
                                                )
                                            }}
                                        />
                                    </div>
                                    <div
                                        style={{
                                            opacity: collapsed ? 0 : 1,
                                            maxWidth: collapsed ? 0 : undefined,
                                            overflow: 'hidden',
                                            transition: 'opacity 0.3s ease, max-width 0.35s ease',
                                            whiteSpace: 'nowrap',
                                            flexShrink: collapsed ? 0 : undefined,
                                        }}
                                    >
                                        <Group gap="xs" wrap="nowrap">
                                            <Checkbox
                                                label="批量INSERT"
                                                checked={
                                                    getGenerateConf('support-batch-insert') || false
                                                }
                                                onChange={(e) => {
                                                    const checked = e.target.checked
                                                    saveGenerateConf(
                                                        'support-batch-insert',
                                                        checked,
                                                    )
                                                }}
                                            />
                                            <div
                                                style={{
                                                    opacity: getGenerateConf('support-batch-insert')
                                                        ? 1
                                                        : 0,
                                                    overflow: 'hidden',
                                                    transition: 'opacity 0.3s ease',
                                                }}
                                            >
                                                <NumberInput
                                                    hideControls
                                                    min={2}
                                                    w={60}
                                                    size="xs"
                                                    value={getGenerateConf('batch-insert-size')}
                                                    onChange={(value) => {
                                                        saveGenerateConf('batch-insert-size', value)
                                                    }}
                                                />
                                            </div>
                                            <Text
                                                size="xs"
                                                style={{
                                                    opacity: getGenerateConf('support-batch-insert')
                                                        ? 1
                                                        : 0,
                                                    overflow: 'hidden',
                                                    transition: 'opacity 0.3s ease',
                                                }}
                                            >
                                                条数
                                            </Text>
                                        </Group>
                                    </div>
                                </>
                            )}
                        </Group>

                        <Group
                            grow
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxHeight: collapsed ? 0 : undefined,
                                overflow: 'hidden',
                                transition: 'opacity 0.3s ease, max-height 0.35s ease',
                            }}
                        >
                            <Select
                                label="SQL输出样式"
                                data={[
                                    { value: 'uppercase', label: '大写' },
                                    { value: 'lowercase', label: '小写' },
                                ]}
                                value={getGenerateConf('sql-output-style') || 'uppercase'}
                                onChange={(value) => {
                                    saveGenerateConf('sql-output-style', value)
                                }}
                            />
                            <Select
                                label="更新语句模式"
                                data={[
                                    { value: 'update', label: '更新差异字段' },
                                    { value: 'update-full', label: '更新全部字段' },
                                    { value: 'insert', label: '转换为delete+insert语句' },
                                ]}
                                value={getGenerateConf('update-statement') || 'update'}
                                onChange={(value) => {
                                    saveGenerateConf('update-statement', value)
                                }}
                            />
                        </Group>

                        <Group
                            grow
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxHeight: collapsed ? 0 : undefined,
                                overflow: 'hidden',
                                transition: 'opacity 0.3s ease, max-height 0.35s ease',
                            }}
                        >
                            <MultiSelect
                                label="结构对比项"
                                data={STRUCTURE_DIFF_ITEM_OPTIONS}
                                value={parseStructureDiffItems(
                                    getGenerateConf('structure-diff-items'),
                                )}
                                onChange={(value) => {
                                    // 后端把空值视为全部对比，这里至少保留一项，避免界面与实际行为不一致
                                    if (value.length === 0) return
                                    saveGenerateConf('structure-diff-items', value.join(','))
                                }}
                            />
                        </Group>

                        <Group
                            grow
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxHeight: collapsed ? 0 : undefined,
                                overflow: 'hidden',
                                transition: 'opacity 0.3s ease, max-height 0.35s ease',
                            }}
                        >
                            <TagsInput
                                label="差异忽略列"
                                placeholder="输入列名后回车"
                                value={getGenerateConf('diff-ignore-columns') || []}
                                onChange={(value) => {
                                    saveGenerateConf(
                                        'diff-ignore-columns',
                                        value.map((v) => v.toLowerCase()),
                                    )
                                }}
                            />
                        </Group>
                    </Stack>
                </Card>
                <div
                    style={{
                        flex: 1,
                        minHeight: 0,
                        overflow: 'hidden',
                        borderRadius: 'var(--mantine-radius-default)',
                        border: '1px solid var(--mantine-color-default-border)',
                        backgroundColor: 'var(--mantine-color-body)',
                    }}
                >
                    <ScrollArea h="100%" offsetScrollbars type="always">
                        <GroupedTableList
                            columns={filteredColumns}
                            selectedTableNames={selectedTableNames}
                            structureAutoCheck={structureAutoCheck}
                            onSelect={handleTableSelect}
                            onUpdateDynamicTableItem={updateDynamicTableItem}
                            onEditConf={handleEditConf}
                            onRemoveTable={handleRemoveTable}
                        />
                    </ScrollArea>
                </div>
            </div>
        )
    },
)

VisualEditor.displayName = 'VisualEditor'
