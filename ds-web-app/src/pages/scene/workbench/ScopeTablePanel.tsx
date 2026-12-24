import type { DynamicTableItem } from '@/utils/scene/configuration-def'
import {
    ActionIcon,
    Badge,
    Button,
    Checkbox,
    Group,
    Menu,
    ScrollArea,
    Select,
    Table,
    Text,
    TextInput,
    Tooltip,
} from '@mantine/core'
import {
    RiArrowDownSLine,
    RiCloseLine,
    RiEyeLine,
    RiEyeOffLine,
    RiRefreshLine,
    RiSearchLine,
    RiSettings3Line,
} from '@remixicon/react'
import { useVirtualizer } from '@tanstack/react-virtual'
import { memo, useCallback, useEffect, useMemo, useRef, useState } from 'react'
import { showModal } from '@/utils/showModal'
import { GroupNameModal } from '../components/GroupNameModal'

export interface ScopeRow {
    tableName: string
    tableComment?: string
    group?: string
    structure?: boolean
    data?: boolean
    disabled?: boolean
    notInDb?: boolean
    confCount: number
}

type BadgeFilter = 'structure' | 'data' | 'rules' | 'ignored'

const ROW_HEIGHT = 52
const VIRTUAL_OVERSCAN = 4

export interface ScopeTablePanelProps {
    rows: ScopeRow[]
    structureAutoCheck: boolean
    onUpdateItem: (tableName: string, patch: Partial<DynamicTableItem>) => void
    onBulkUpdate: (tableNames: string[], patch: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
    refreshing?: boolean
    onRefresh?: () => void
}

interface ScopeTableRowProps {
    row: ScopeRow
    checked: boolean
    structureChecked: boolean
    structureAutoCheck: boolean
    onToggle: (tableName: string) => void
    onUpdateItem: (tableName: string, patch: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
}

const ScopeTableRow = memo(function ScopeTableRow({
    row,
    checked,
    structureChecked,
    structureAutoCheck,
    onToggle,
    onUpdateItem,
    onEditConf,
    onRemoveTable,
}: ScopeTableRowProps) {
    return (
        <Table.Tr
            style={{
                height: ROW_HEIGHT,
                opacity: row.disabled ? 0.55 : 1,
                backgroundColor: checked
                    ? 'var(--mantine-color-blue-light)'
                    : undefined,
            }}
        >
            <Table.Td>
                <Checkbox
                    size="xs"
                    aria-label={`选择 ${row.tableName}`}
                    checked={checked}
                    onChange={() => onToggle(row.tableName)}
                />
            </Table.Td>
            <Table.Td>
                <Group gap={6} wrap="nowrap">
                    <Text
                        size="sm"
                        fw={500}
                        truncate
                        title={row.tableName}
                        td={row.disabled ? 'line-through' : undefined}
                        c={row.notInDb ? 'red' : undefined}
                    >
                        {row.tableName}
                    </Text>
                    {row.notInDb && (
                        <>
                            <Badge size="xs" variant="light" color="red">
                                库中不存在
                            </Badge>
                            <Tooltip label="从配置中移除">
                                <ActionIcon
                                    size="xs"
                                    variant="subtle"
                                    color="red"
                                    aria-label={`移除 ${row.tableName}`}
                                    onClick={() => onRemoveTable(row.tableName)}
                                >
                                    <RiCloseLine size={13} />
                                </ActionIcon>
                            </Tooltip>
                        </>
                    )}
                </Group>
                {row.tableComment && (
                    <Text
                        size="xs"
                        c="dimmed"
                        truncate
                        title={row.tableComment}
                    >
                        {row.tableComment}
                    </Text>
                )}
            </Table.Td>
            <Table.Td>
                <Text size="xs" c="dimmed" truncate>
                    {row.group || '—'}
                </Text>
            </Table.Td>
            <Table.Td ta="center">
                <Checkbox
                    size="xs"
                    aria-label={`${row.tableName} 结构`}
                    checked={structureChecked}
                    disabled={row.disabled || structureAutoCheck}
                    onChange={() =>
                        onUpdateItem(row.tableName, {
                            structure: !row.structure,
                        })
                    }
                />
            </Table.Td>
            <Table.Td ta="center">
                <Checkbox
                    size="xs"
                    aria-label={`${row.tableName} 数据`}
                    checked={!!row.data}
                    disabled={row.disabled}
                    onChange={() =>
                        onUpdateItem(row.tableName, {
                            data: !row.data,
                        })
                    }
                />
            </Table.Td>
            <Table.Td>
                <Button
                    size="compact-xs"
                    variant={row.confCount > 0 ? 'light' : 'subtle'}
                    color={row.confCount > 0 ? 'violet' : 'gray'}
                    disabled={row.disabled}
                    leftSection={<RiSettings3Line size={13} />}
                    onClick={() => onEditConf(row.tableName)}
                >
                    {row.confCount > 0 ? `规则 ${row.confCount}` : '规则'}
                </Button>
            </Table.Td>
            <Table.Td ta="center">
                <Tooltip label={row.disabled ? '恢复该表' : '忽略该表'}>
                    <ActionIcon
                        size="sm"
                        variant="subtle"
                        color="gray"
                        aria-label={
                            row.disabled
                                ? `恢复 ${row.tableName}`
                                : `忽略 ${row.tableName}`
                        }
                        onClick={() =>
                            onUpdateItem(row.tableName, {
                                disabled: !row.disabled,
                            })
                        }
                    >
                        {row.disabled ? (
                            <RiEyeOffLine size={15} />
                        ) : (
                            <RiEyeLine size={15} />
                        )}
                    </ActionIcon>
                </Tooltip>
            </Table.Td>
        </Table.Tr>
    )
})

export function ScopeTablePanel({
    rows,
    structureAutoCheck,
    onUpdateItem,
    onBulkUpdate,
    onEditConf,
    onRemoveTable,
    refreshing,
    onRefresh,
}: ScopeTablePanelProps) {
    const [keyword, setKeyword] = useState('')
    const [groupFilter, setGroupFilter] = useState('all')
    // 首次进入时的默认筛选：开启结构自动检测只看「数据」，否则同时看「数据」与「结构」
    const [badgeFilters, setBadgeFilters] = useState<Set<BadgeFilter>>(
        () => new Set<BadgeFilter>(structureAutoCheck ? ['data'] : ['data', 'structure']),
    )
    const [selected, setSelected] = useState<Set<string>>(new Set())
    const viewportRef = useRef<HTMLDivElement>(null)

    // 「自动对比结构」仅为状态展示，开启后不作为可点击的筛选条件
    useEffect(() => {
        if (!structureAutoCheck) return
        setBadgeFilters((prev) => {
            if (!prev.has('structure')) return prev
            const next = new Set(prev)
            next.delete('structure')
            return next
        })
    }, [structureAutoCheck])

    const rowNames = useMemo(() => new Set(rows.map((row) => row.tableName)), [rows])

    // 表清单刷新后，自动剔除已不存在的选中项
    const selectedNames = useMemo(
        () => new Set([...selected].filter((name) => rowNames.has(name))),
        [selected, rowNames],
    )
    const existingGroups = useMemo(
        () =>
            [...new Set(rows.map((row) => row.group).filter((group): group is string => !!group))]
                .sort((a, b) => a.localeCompare(b)),
        [rows],
    )

    const groupOptions = useMemo(() => {
        const counts = new Map<string, number>()
        let ungroupedCount = 0
        for (const row of rows) {
            if (row.group) {
                counts.set(row.group, (counts.get(row.group) || 0) + 1)
            } else {
                ungroupedCount++
            }
        }
        const options = [
            { value: 'all', label: `全部分组 (${rows.length})` },
            ...[...counts.entries()]
                .sort((a, b) => a[0].localeCompare(b[0]))
                .map(([group, count]) => ({ value: group, label: `${group} (${count})` })),
        ]
        if (ungroupedCount > 0) {
            options.push({ value: '__ungrouped__', label: `未分组 (${ungroupedCount})` })
        }
        return options
    }, [rows])

    const summary = useMemo(
        () => ({
            structure: rows.filter((row) => !row.disabled && (structureAutoCheck || row.structure))
                .length,
            data: rows.filter((row) => !row.disabled && row.data).length,
            rules: rows.filter((row) => row.confCount > 0).length,
            ignored: rows.filter((row) => row.disabled).length,
        }),
        [rows, structureAutoCheck],
    )

    const filteredRows = useMemo(() => {
        const kw = keyword.trim().toLowerCase()
        return rows.filter((row) => {
            if (groupFilter === '__ungrouped__') {
                if (row.group) return false
            } else if (groupFilter !== 'all' && row.group !== groupFilter) {
                return false
            }
            if (kw) {
                const haystack = `${row.tableName} ${row.tableComment || ''}`.toLowerCase()
                if (!haystack.includes(kw)) return false
            }
            if (badgeFilters.size > 0) {
                const matched =
                    (badgeFilters.has('structure') &&
                        !row.disabled &&
                        (structureAutoCheck || !!row.structure)) ||
                    (badgeFilters.has('data') && !row.disabled && !!row.data) ||
                    (badgeFilters.has('rules') && row.confCount > 0) ||
                    (badgeFilters.has('ignored') && !!row.disabled)
                if (!matched) return false
            }
            return true
        })
    }, [rows, keyword, groupFilter, badgeFilters, structureAutoCheck])

    const filteredSelectedCount = useMemo(
        () => filteredRows.filter((row) => selectedNames.has(row.tableName)).length,
        [filteredRows, selectedNames],
    )
    const hasSelection = selectedNames.size > 0
    const allFilteredSelected =
        filteredRows.length > 0 && filteredSelectedCount === filteredRows.length
    const someFilteredSelected = filteredSelectedCount > 0 && !allFilteredSelected
    const selectedHasGroup = useMemo(
        () => rows.some((row) => selectedNames.has(row.tableName) && !!row.group),
        [rows, selectedNames],
    )

    const getScrollElement = useCallback(() => viewportRef.current, [])
    const estimateRowSize = useCallback(() => ROW_HEIGHT, [])
    const rowVirtualizer = useVirtualizer({
        count: filteredRows.length,
        getScrollElement,
        estimateSize: estimateRowSize,
        overscan: VIRTUAL_OVERSCAN,
    })
    const virtualRows = rowVirtualizer.getVirtualItems()
    const firstVirtualRow = virtualRows[0]
    const lastVirtualRow = virtualRows[virtualRows.length - 1]
    const topSpacerHeight = firstVirtualRow?.start ?? 0
    const bottomSpacerHeight = Math.max(
        0,
        rowVirtualizer.getTotalSize() - (lastVirtualRow?.end ?? 0),
    )

    const toggleRow = useCallback((tableName: string) => {
        setSelected((prev) => {
            const next = new Set(prev)
            if (next.has(tableName)) {
                next.delete(tableName)
            } else {
                next.add(tableName)
            }
            return next
        })
    }, [])

    function toggleAllFiltered() {
        setSelected((prev) => {
            const next = new Set(prev)
            if (allFilteredSelected) {
                for (const row of filteredRows) {
                    next.delete(row.tableName)
                }
            } else {
                for (const row of filteredRows) {
                    next.add(row.tableName)
                }
            }
            return next
        })
    }

    function resetScroll() {
        rowVirtualizer.scrollToOffset(0)
        viewportRef.current?.scrollTo({ top: 0 })
    }

    function applyBulk(patch: Partial<DynamicTableItem>) {
        if (selectedNames.size === 0) return
        onBulkUpdate([...selectedNames], patch)
    }

    function openGroupModal() {
        if (selectedNames.size === 0) return
        const selectedGroups = new Set(
            rows
                .filter((row) => selectedNames.has(row.tableName))
                .map((row) => row.group)
                .filter((group): group is string => !!group),
        )
        const initialValue = selectedGroups.size === 1 ? [...selectedGroups][0] : ''
        showModal((options) => ({
            title: `设置分组（已选 ${selectedNames.size} 张表）`,
            children: (
                <GroupNameModal
                    doClose={options.doClose}
                    existingGroups={existingGroups}
                    initialValue={initialValue}
                    onConfirm={(groupName) => {
                        applyBulk({ group: groupName })
                        options.doClose()
                    }}
                />
            ),
        }))
    }

    function clearGroup() {
        applyBulk({ group: undefined })
    }

    return (
        <div
            style={{
                display: 'flex',
                flexDirection: 'column',
                height: '100%',
                minHeight: 0,
                border: '1px solid var(--mantine-color-default-border)',
                borderRadius: 'var(--mantine-radius-md)',
                backgroundColor: 'var(--mantine-color-body)',
                overflow: 'hidden',
            }}
        >
            <div style={{ padding: '12px 16px 8px' }}>
                <Group justify="space-between" align="center" gap="xs">
                    <Text size="sm" fw={500}>
                        表范围
                    </Text>
                    <Group gap={6}>
                        {(
                            [
                                {
                                    key: 'structure',
                                    label: '结构',
                                    display: structureAutoCheck
                                        ? '自动对比结构'
                                        : `结构 ${summary.structure}`,
                                    color: 'blue',
                                },
                                {
                                    key: 'data',
                                    label: '数据',
                                    display: `数据 ${summary.data}`,
                                    color: 'green',
                                },
                                {
                                    key: 'rules',
                                    label: '规则',
                                    display: `规则 ${summary.rules}`,
                                    color: 'violet',
                                },
                                {
                                    key: 'ignored',
                                    label: '忽略',
                                    display: `忽略 ${summary.ignored}`,
                                    color: 'gray',
                                },
                            ] as const
                        ).map((item) => {
                            if (item.key === 'structure' && structureAutoCheck) {
                                return (
                                    <Tooltip
                                        key={item.key}
                                        label="已开启结构自动检测，所有未忽略的表都会对比结构"
                                    >
                                        <Badge
                                            size="sm"
                                            variant="light"
                                            color={item.color}
                                        >
                                            {item.display}
                                        </Badge>
                                    </Tooltip>
                                )
                            }
                            const active = badgeFilters.has(item.key)
                            return (
                                <Tooltip
                                    key={item.key}
                                    label={active ? `取消${item.label}筛选` : `筛选${item.label}`}
                                >
                                    <Badge
                                        component="button"
                                        size="sm"
                                        variant={active ? 'filled' : 'light'}
                                        color={item.color}
                                        aria-label={`按${item.label}筛选`}
                                        onClick={() => {
                                            setBadgeFilters((prev) => {
                                                const next = new Set(prev)
                                                if (next.has(item.key)) {
                                                    next.delete(item.key)
                                                } else {
                                                    next.add(item.key)
                                                }
                                                return next
                                            })
                                            resetScroll()
                                        }}
                                        style={{ cursor: 'pointer' }}
                                    >
                                        {item.display}
                                    </Badge>
                                </Tooltip>
                            )
                        })}
                        {onRefresh && (
                            <Tooltip label="刷新缓存">
                                <ActionIcon
                                    size="sm"
                                    variant="subtle"
                                    aria-label="刷新缓存"
                                    loading={refreshing}
                                    onClick={onRefresh}
                                >
                                    <RiRefreshLine size={14} color="var(--ai-color)" />
                                </ActionIcon>
                            </Tooltip>
                        )}
                    </Group>
                </Group>
            </div>

            <Group gap="xs" px="md" pb="xs" wrap="wrap">
                <TextInput
                    size="xs"
                    w={210}
                    placeholder="搜索表名或注释"
                    leftSection={<RiSearchLine size={14} />}
                    value={keyword}
                    onChange={(event) => {
                        setKeyword(event.currentTarget.value)
                        resetScroll()
                    }}
                    rightSection={
                        keyword ? (
                            <ActionIcon
                                size="xs"
                                variant="subtle"
                                color="gray"
                                aria-label="清空搜索"
                                onClick={() => {
                                    setKeyword('')
                                    resetScroll()
                                }}
                            >
                                <RiCloseLine size={13} />
                            </ActionIcon>
                        ) : null
                    }
                />
                <Select
                    size="xs"
                    w={160}
                    aria-label="按分组筛选"
                    data={groupOptions}
                    value={groupFilter}
                    onChange={(value) => {
                        setGroupFilter(value || 'all')
                        resetScroll()
                    }}
                    allowDeselect={false}
                    comboboxProps={{ withinPortal: true }}
                />
            </Group>

            <Group
                justify="space-between"
                gap="xs"
                px="md"
                pb="sm"
                wrap="wrap"
                style={{ borderBottom: '1px solid var(--mantine-color-default-border)' }}
            >
                <Text size="xs" c="dimmed">
                    共 {rows.length} 张表，当前筛选 {filteredRows.length} 张
                    {hasSelection ? `，已选 ${selectedNames.size} 张` : ''}
                </Text>
                {hasSelection && (
                    <Group gap={4} wrap="wrap">
                        <Menu shadow="md" width={140} position="bottom-end" withinPortal>
                            <Menu.Target>
                                <Button
                                    size="compact-xs"
                                    variant="light"
                                    color="violet"
                                    rightSection={<RiArrowDownSLine size={12} />}
                                >
                                    分组
                                </Button>
                            </Menu.Target>
                            <Menu.Dropdown>
                                <Menu.Item onClick={openGroupModal}>设置分组</Menu.Item>
                                <Menu.Item disabled={!selectedHasGroup} onClick={clearGroup}>
                                    清除分组
                                </Menu.Item>
                            </Menu.Dropdown>
                        </Menu>
                        <Menu shadow="md" width={140} position="bottom-end" withinPortal>
                            <Menu.Target>
                                <Button
                                    size="compact-xs"
                                    variant="light"
                                    color="blue"
                                    disabled={structureAutoCheck}
                                    rightSection={<RiArrowDownSLine size={12} />}
                                >
                                    结构
                                </Button>
                            </Menu.Target>
                            <Menu.Dropdown>
                                <Menu.Item onClick={() => applyBulk({ structure: true })}>
                                    启用结构对比
                                </Menu.Item>
                                <Menu.Item onClick={() => applyBulk({ structure: false })}>
                                    关闭结构对比
                                </Menu.Item>
                            </Menu.Dropdown>
                        </Menu>
                        <Menu shadow="md" width={140} position="bottom-end" withinPortal>
                            <Menu.Target>
                                <Button
                                    size="compact-xs"
                                    variant="light"
                                    color="green"
                                    rightSection={<RiArrowDownSLine size={12} />}
                                >
                                    数据
                                </Button>
                            </Menu.Target>
                            <Menu.Dropdown>
                                <Menu.Item onClick={() => applyBulk({ data: true })}>
                                    启用数据对比
                                </Menu.Item>
                                <Menu.Item onClick={() => applyBulk({ data: false })}>
                                    关闭数据对比
                                </Menu.Item>
                            </Menu.Dropdown>
                        </Menu>
                        <Menu shadow="md" width={140} position="bottom-end" withinPortal>
                            <Menu.Target>
                                <Button
                                    size="compact-xs"
                                    variant="light"
                                    color="gray"
                                    rightSection={<RiArrowDownSLine size={12} />}
                                >
                                    忽略
                                </Button>
                            </Menu.Target>
                            <Menu.Dropdown>
                                <Menu.Item onClick={() => applyBulk({ disabled: true })}>
                                    忽略
                                </Menu.Item>
                                <Menu.Item onClick={() => applyBulk({ disabled: false })}>
                                    恢复
                                </Menu.Item>
                            </Menu.Dropdown>
                        </Menu>
                    </Group>
                )}
            </Group>

            <div style={{ flex: 1, minHeight: 0 }}>
                <ScrollArea
                    h="100%"
                    type="auto"
                    offsetScrollbars
                    scrollbarSize={6}
                    viewportRef={viewportRef}
                >
                    <Table
                        stickyHeader
                        withRowBorders
                        highlightOnHover
                        verticalSpacing={4}
                        horizontalSpacing="xs"
                        fz="xs"
                        style={{ width: '100%', minWidth: 500, tableLayout: 'fixed' }}
                    >
                        <Table.Thead>
                            <Table.Tr>
                                <Table.Th w={32}>
                                    <Checkbox
                                        size="xs"
                                        aria-label="选择当前筛选的全部表"
                                        checked={allFilteredSelected}
                                        indeterminate={someFilteredSelected}
                                        onChange={toggleAllFiltered}
                                        disabled={filteredRows.length === 0}
                                    />
                                </Table.Th>
                                <Table.Th>表名</Table.Th>
                                <Table.Th w={72}>分组</Table.Th>
                                <Table.Th w={48} ta="center">
                                    结构
                                </Table.Th>
                                <Table.Th w={48} ta="center">
                                    数据
                                </Table.Th>
                                <Table.Th w={80}>规则</Table.Th>
                                <Table.Th w={44} ta="center">
                                    忽略
                                </Table.Th>
                            </Table.Tr>
                        </Table.Thead>
                        <Table.Tbody>
                            {filteredRows.length === 0 ? (
                                <Table.Tr>
                                    <Table.Td colSpan={7}>
                                        <Text size="xs" c="dimmed" ta="center" py="xl">
                                            没有匹配的表
                                        </Text>
                                    </Table.Td>
                                </Table.Tr>
                            ) : (
                                <>
                                    {topSpacerHeight > 0 && (
                                        <Table.Tr
                                            aria-hidden
                                            style={{
                                                height: topSpacerHeight,
                                                pointerEvents: 'none',
                                            }}
                                        >
                                            <Table.Td
                                                colSpan={7}
                                                style={{ padding: 0, border: 0 }}
                                            />
                                        </Table.Tr>
                                    )}
                                    {virtualRows.map((virtualRow) => {
                                        const row = filteredRows[virtualRow.index]
                                        if (!row) return null
                                        const checked = selectedNames.has(row.tableName)
                                        const structureChecked =
                                            structureAutoCheck || !!row.structure
                                        return (
                                            <ScopeTableRow
                                                key={row.tableName}
                                                row={row}
                                                checked={checked}
                                                structureChecked={structureChecked}
                                                structureAutoCheck={structureAutoCheck}
                                                onToggle={toggleRow}
                                                onUpdateItem={onUpdateItem}
                                                onEditConf={onEditConf}
                                                onRemoveTable={onRemoveTable}
                                            />
                                        )
                                    })}
                                    {bottomSpacerHeight > 0 && (
                                        <Table.Tr
                                            aria-hidden
                                            style={{
                                                height: bottomSpacerHeight,
                                                pointerEvents: 'none',
                                            }}
                                        >
                                            <Table.Td
                                                colSpan={7}
                                                style={{ padding: 0, border: 0 }}
                                            />
                                        </Table.Tr>
                                    )}
                                </>
                            )}
                        </Table.Tbody>
                    </Table>
                </ScrollArea>
            </div>
        </div>
    )
}
