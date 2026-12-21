import { useMemo, useState, useEffect } from 'react'
import {
    ActionIcon,
    Alert,
    Badge,
    Box,
    Group,
    Modal,
    Paper,
    Progress,
    SimpleGrid,
    Stack,
    Tabs,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import {
    RiArrowRightDoubleLine,
    RiCloseLine,
    RiErrorWarningLine,
    RiArrowLeftRightLine,
    RiInformationLine,
    RiSearchLine,
} from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { fileApis } from '@/api/file'
import { DatabaseSummary, hasDatabaseInfo } from '@/components/DatabaseSummary'
import { $devDatabase, $testDatabase } from '@/store/scene'
import { $theme } from '@/store/ui'
import { DataDiffView } from './DataDiffView'
import { CustomHandledList, ObjectDetail } from './ObjectDiffView'
import {
    ChangeTag,
    EmptyState,
    OBJECT_KIND_LABEL,
    OBJECT_KIND_ORDER,
    dataTotals,
    formatGeneratedAt,
    structureChangeCount,
    tableHasDiff,
} from './primitives'
import { StructureDiffView } from './StructureDiffView'
import type { DiffReport, DiffViewerModalProps, ObjectDiff, TableDiff } from './types'
import './diff-viewer.css'

type SidebarMode = 'tables' | 'objects'
type TableFilter = 'diff' | 'all'
type DetailTab = 'structure' | 'data'

interface ObjectEntry {
    obj: ObjectDiff
    index: number
}

function ReportSummary({ report }: { report: DiffReport }) {
    const { summary } = report
    const fmt = (n: number) => n.toLocaleString('en-US')
    const structureTotal =
        summary.structure.added + summary.structure.modified + summary.structure.removed
    const dataTotal =
        summary.data.inserted + summary.data.modified + summary.data.deleted
    const objectTotal = summary.objects.added + summary.objects.modified + summary.objects.removed
    const objectParts: { text: string; color: string }[] = []
    if (summary.objects.added > 0) {
        objectParts.push({ text: `新增 ${fmt(summary.objects.added)}`, color: 'var(--dv-add)' })
    }
    if (summary.objects.modified > 0) {
        objectParts.push({ text: `修改 ${fmt(summary.objects.modified)}`, color: 'var(--dv-mod)' })
    }
    if (summary.objects.removed > 0) {
        objectParts.push({ text: `删除 ${fmt(summary.objects.removed)}`, color: 'var(--dv-del)' })
    }
    if (summary.objects.skipped > 0) {
        objectParts.push({
            text: `仅目标端 ${fmt(summary.objects.skipped)}`,
            color: 'var(--dv-dim)',
        })
    }

    const structureSegments = [
        { value: summary.structure.added, color: 'green' },
        { value: summary.structure.modified, color: 'yellow' },
        { value: summary.structure.removed, color: 'red' },
    ]
    const dataSegments = [
        { value: summary.data.inserted, color: 'green' },
        { value: summary.data.modified, color: 'yellow' },
        { value: summary.data.deleted, color: 'red' },
    ]

    const renderBar = (segments: { value: number; color: string }[], total: number) => (
        <Progress.Root size={4} radius="xl" mt={1}>
            {total > 0 &&
                segments
                    .filter((segment) => segment.value > 0)
                    .map((segment, index) => (
                        <Progress.Section
                            key={index}
                            value={(segment.value / total) * 100}
                            color={segment.color}
                        />
                    ))}
        </Progress.Root>
    )

    const renderFootDot = (text: string, color: string) => (
        <Group gap={4} wrap="nowrap" align="center" style={{ color }}>
            <Box
                w={5}
                h={5}
                style={{ borderRadius: '50%', background: color, flexShrink: 0 }}
            />
            <Text size="xs" style={{ color, fontSize: 11 }}>
                {text}
            </Text>
        </Group>
    )

    return (
        <div className="dv-summary">
            <SimpleGrid
                cols={{ base: 2, md: 4 }}
                spacing={8}
                style={{ padding: '10px 22px 6px' }}
            >
                <Paper withBorder shadow="none" radius="md" px="sm" py={6} className="dv-stat-card">
                    <Stack gap={4}>
                        <Text size="xs" c="dimmed" style={{ fontSize: 11 }}>
                            对比表
                        </Text>
                        <Text
                            fw={700}
                            style={{ fontSize: 22, lineHeight: 1.1, letterSpacing: -0.3 }}
                        >
                            {fmt(summary.tables.compared)}
                            <Text span fw={400} c="dimmed" ml={4} style={{ fontSize: 11 }}>
                                张
                            </Text>
                        </Text>
                        <Group gap="xs" wrap="wrap">
                            {renderFootDot(
                                `${fmt(summary.tables.withDiff)} 张有差异`,
                                summary.tables.withDiff > 0 ? 'var(--dv-mod)' : 'var(--dv-dim)',
                            )}
                        </Group>
                    </Stack>
                </Paper>
                <Paper withBorder shadow="none" radius="md" px="sm" py={6} className="dv-stat-card">
                    <Stack gap={4}>
                        <Text size="xs" c="dimmed" style={{ fontSize: 11 }}>
                            结构差异
                        </Text>
                        <Text
                            fw={700}
                            style={{ fontSize: 22, lineHeight: 1.1, letterSpacing: -0.3 }}
                        >
                            {fmt(structureTotal)}
                            <Text span fw={400} c="dimmed" ml={4} style={{ fontSize: 11 }}>
                                处
                            </Text>
                        </Text>
                        {renderBar(structureSegments, structureTotal)}
                        <Group gap="sm" wrap="wrap">
                            <Text
                                size="xs"
                                style={{
                                    fontSize: 11,
                                    color:
                                        summary.structure.added > 0
                                            ? 'var(--dv-add)'
                                            : 'var(--dv-dim)',
                                }}
                            >
                                新增 {fmt(summary.structure.added)}
                            </Text>
                            <Text
                                size="xs"
                                style={{
                                    fontSize: 11,
                                    color:
                                        summary.structure.modified > 0
                                            ? 'var(--dv-mod)'
                                            : 'var(--dv-dim)',
                                }}
                            >
                                修改 {fmt(summary.structure.modified)}
                            </Text>
                            <Text
                                size="xs"
                                style={{
                                    fontSize: 11,
                                    color:
                                        summary.structure.removed > 0
                                            ? 'var(--dv-del)'
                                            : 'var(--dv-dim)',
                                }}
                            >
                                删除 {fmt(summary.structure.removed)}
                            </Text>
                        </Group>
                    </Stack>
                </Paper>
                <Paper withBorder shadow="none" radius="md" px="sm" py={6} className="dv-stat-card">
                    <Stack gap={4}>
                        <Group justify="space-between" gap="xs" wrap="nowrap">
                            <Text size="xs" c="dimmed" style={{ fontSize: 11 }}>
                                数据差异
                            </Text>
                            <Text size="xs" c="dimmed" style={{ fontSize: 11 }}>
                                共 {fmt(dataTotal)} 条
                            </Text>
                        </Group>
                        <Group gap="sm" align="flex-start" wrap="nowrap">
                            <Stack gap={0}>
                                <Text
                                    fw={700}
                                    style={{ fontSize: 18, lineHeight: 1.1, color: 'var(--dv-add)' }}
                                >
                                    {fmt(summary.data.inserted)}
                                </Text>
                                <Text size="xs" c="dimmed" style={{ fontSize: 10 }}>
                                    新增
                                </Text>
                            </Stack>
                            <Stack gap={0}>
                                <Text
                                    fw={700}
                                    style={{ fontSize: 18, lineHeight: 1.1, color: 'var(--dv-mod)' }}
                                >
                                    {fmt(summary.data.modified)}
                                </Text>
                                <Text size="xs" c="dimmed" style={{ fontSize: 10 }}>
                                    更新
                                </Text>
                            </Stack>
                            <Stack gap={0}>
                                <Text
                                    fw={700}
                                    style={{ fontSize: 18, lineHeight: 1.1, color: 'var(--dv-del)' }}
                                >
                                    {fmt(summary.data.deleted)}
                                </Text>
                                <Text size="xs" c="dimmed" style={{ fontSize: 10 }}>
                                    删除
                                </Text>
                            </Stack>
                        </Group>
                        {renderBar(dataSegments, dataTotal)}
                    </Stack>
                </Paper>
                <Paper withBorder shadow="none" radius="md" px="sm" py={6} className="dv-stat-card">
                    <Stack gap={4}>
                        <Text size="xs" c="dimmed" style={{ fontSize: 11 }}>
                            Schema 对象
                        </Text>
                        <Text
                            fw={700}
                            style={{ fontSize: 22, lineHeight: 1.1, letterSpacing: -0.3 }}
                        >
                            {fmt(objectTotal)}
                            <Text span fw={400} c="dimmed" ml={4} style={{ fontSize: 11 }}>
                                处
                            </Text>
                        </Text>
                        <Group gap="sm" wrap="wrap">
                            {objectParts.length > 0
                                ? objectParts.map((part) => (
                                      <Box key={part.text}>{renderFootDot(part.text, part.color)}</Box>
                                  ))
                                : renderFootDot('无差异', 'var(--dv-add)')}
                        </Group>
                    </Stack>
                </Paper>
            </SimpleGrid>
            {report.customHandled.length > 0 && (
                <Stack gap="xs" style={{ padding: '0 22px 12px' }}>
                    <Alert
                        color="gray"
                        variant="light"
                        radius="md"
                        p="xs"
                        icon={<RiInformationLine size={16} />}
                    >
                        <Text size="xs">
                            {report.customHandled.length} 处由自定义拦截器生成，无结构化差异
                        </Text>
                    </Alert>
                </Stack>
            )}
        </div>
    )
}

function TableMetaChips({ table }: { table: TableDiff }) {
    const st = structureChangeCount(table)
    const dt = dataTotals(table)
    const hasDiff = tableHasDiff(table)
    return (
        <div className="dv-table-stats">
            {table.customHandlers && table.customHandlers.length > 0 && (
                <span className="dv-chip dv-chip--muted">含自定义生成</span>
            )}
            {dt.fullOverwrite && <span className="dv-chip dv-tone--mod">全量覆盖</span>}
            {st > 0 && (
                <span className="dv-stat-inline dv-tone--mod">
                    结构 <strong>{st}</strong>
                </span>
            )}
            {dt.inserted > 0 && (
                <span className="dv-stat-inline dv-tone--add">
                    新增 <strong>{dt.inserted}</strong>
                </span>
            )}
            {dt.modified > 0 && (
                <span className="dv-stat-inline dv-tone--mod">
                    更新 <strong>{dt.modified}</strong>
                </span>
            )}
            {dt.deleted > 0 && (
                <span className="dv-stat-inline dv-tone--del">
                    删除 <strong>{dt.deleted}</strong>
                </span>
            )}
            {!hasDiff && <span className="dv-chip dv-chip--muted">无差异</span>}
        </div>
    )
}

function ObjectNavItem({
    entry,
    active,
    onSelect,
}: {
    entry: ObjectEntry
    active: boolean
    onSelect: () => void
}) {
    const { obj } = entry
    return (
        <button
            type="button"
            className={`dv-nav-item ${active ? 'is-active' : ''}`}
            onClick={onSelect}
            title={obj.name}
        >
            <span className="dv-nav-name">
                {obj.name}
                {obj.tableName ? <span className="dv-nav-sub"> · {obj.tableName}</span> : null}
            </span>
            <span className="dv-nav-meta">
                <ChangeTag change={obj.change} />
            </span>
        </button>
    )
}

export function DiffViewerModal({ opened, onClose, filename, sceneId, domain }: DiffViewerModalProps) {
    const theme = useAtomValue($theme)
    const devDatabase = useAtomValue($devDatabase)
    const testDatabase = useAtomValue($testDatabase)
    const [mode, setMode] = useState<SidebarMode>('tables')
    const [selectedTable, setSelectedTable] = useState<string | null>(null)
    const [selectedObject, setSelectedObject] = useState<number | null>(null)
    const [tableFilter, setTableFilter] = useState<TableFilter>('diff')
    const [search, setSearch] = useState('')
    const [detailTab, setDetailTab] = useState<DetailTab>('structure')

    const {
        data: report,
        loading,
        error,
    } = useRequest(
        async () => {
            if (!filename) return null
            const raw = await fileApis.content(sceneId, domain, filename, 'diff')
            const parsed = typeof raw === 'string' ? JSON.parse(raw) : raw
            return parsed as DiffReport
        },
        {
            ready: opened && !!filename,
            refreshDeps: [filename, sceneId, domain, opened],
        },
    )

    useEffect(() => {
        setMode('tables')
        setSelectedTable(null)
        setSelectedObject(null)
        setTableFilter('diff')
        setSearch('')
        setDetailTab('structure')
    }, [filename, opened])

    const tables = useMemo(() => report?.tables ?? [], [report])
    const objects = useMemo(() => report?.objects ?? [], [report])

    const diffTableCount = useMemo(() => tables.filter(tableHasDiff).length, [tables])
    const hasAnyTableDiff = diffTableCount > 0
    const effectiveFilter: TableFilter = hasAnyTableDiff ? tableFilter : 'all'

    const sortedTables = useMemo(
        () =>
            [...tables].sort((a, b) => {
                const da = tableHasDiff(a) ? 0 : 1
                const db = tableHasDiff(b) ? 0 : 1
                if (da !== db) return da - db
                return a.name.localeCompare(b.name)
            }),
        [tables],
    )

    const filteredTables = useMemo(() => {
        const keyword = search.trim().toLowerCase()
        return sortedTables.filter((table) => {
            if (effectiveFilter === 'diff' && !tableHasDiff(table)) return false
            if (keyword && !table.name.toLowerCase().includes(keyword)) return false
            return true
        })
    }, [sortedTables, effectiveFilter, search])

    const currentTable = filteredTables.find((t) => t.name === selectedTable) ?? filteredTables[0] ?? null

    const objectEntries = useMemo<ObjectEntry[]>(
        () => objects.map((obj, index) => ({ obj, index })),
        [objects],
    )

    const objectGroups = useMemo(() => {
        const map = new Map<string, ObjectEntry[]>()
        objectEntries.forEach((entry) => {
            const list = map.get(entry.obj.kind) ?? []
            list.push(entry)
            map.set(entry.obj.kind, list)
        })
        const kinds = Array.from(map.keys()).sort((a, b) => {
            const ia = OBJECT_KIND_ORDER.indexOf(a)
            const ib = OBJECT_KIND_ORDER.indexOf(b)
            return (ia === -1 ? 99 : ia) - (ib === -1 ? 99 : ib)
        })
        return kinds.map((kind) => ({ kind, items: map.get(kind)! }))
    }, [objectEntries])

    const currentObjectEntry =
        objectEntries.find((entry) => entry.index === selectedObject) ?? objectEntries[0] ?? null

    const detailTabs: DetailTab[] = []
    if (currentTable?.structure) detailTabs.push('structure')
    if (currentTable?.data) detailTabs.push('data')
    const activeDetailTab: DetailTab = detailTabs.includes(detailTab)
        ? detailTab
        : (detailTabs[0] ?? 'structure')

    const tableDataHint = currentTable?.data
        ? currentTable.data.mode === 'fullOverwrite'
            ? currentTable.data.devRows
                ? `全量 ${currentTable.data.devRows} 行`
                : '全量'
            : String(
                  currentTable.data.inserted.total +
                      currentTable.data.modified.total +
                      currentTable.data.deleted.total,
              )
        : '0'

    const header = (
        <div className="dv-header">
            <div className="dv-header-row">
                <div className="dv-title-block">
                    <ThemeIcon size="md" radius="md" variant="light" color="violet">
                        <RiArrowLeftRightLine size={15} color="var(--ti-color)" />
                    </ThemeIcon>
                    <div className="dv-file-text">
                        <span className="dv-filename">{filename}</span>
                        {report && (
                            <div className="dv-subline">
                                <span className="dv-subitem">
                                    生成于 {formatGeneratedAt(report.generatedAt)}
                                </span>
                            </div>
                        )}
                    </div>
                </div>
                <div className="dv-header-center">
                    {report && (
                        <span className="dv-flow">
                            {hasDatabaseInfo(devDatabase) ? (
                                <DatabaseSummary database={devDatabase} />
                            ) : (
                                <span className="dv-flow-side">
                                    <span className="dv-env">{report.direction.source}</span>
                                    <span className="dv-env-note">基准</span>
                                </span>
                            )}
                            <RiArrowRightDoubleLine size={16} />
                            {hasDatabaseInfo(testDatabase) ? (
                                <DatabaseSummary database={testDatabase} />
                            ) : (
                                <span className="dv-flow-side">
                                    <span className="dv-env">{report.direction.target}</span>
                                    <span className="dv-env-note">目标</span>
                                </span>
                            )}
                        </span>
                    )}
                </div>
                <div className="dv-header-actions">
                    <Tooltip label="关闭" position="left">
                        <ActionIcon
                            variant="subtle"
                            color="gray"
                            size="lg"
                            aria-label="关闭差异报告"
                            onClick={onClose}
                        >
                            <RiCloseLine size={18} />
                        </ActionIcon>
                    </Tooltip>
                </div>
            </div>
        </div>
    )

    return (
        <Modal
            opened={opened}
            onClose={onClose}
            size="min(1460px, 96vw)"
            centered
            withCloseButton={false}
            title={header}
            classNames={{
                content: 'dv-modal-content',
                header: 'dv-modal-header',
                body: 'dv-modal-body',
            }}
        >
            <div className="dv-root">
                <span className="dv-focus-anchor" data-autofocus tabIndex={-1} aria-hidden="true" />
                {loading && (
                    <div className="dv-state">
                        <span className="dv-spinner" aria-hidden />
                        <p className="dv-state-title">正在读取差异报告…</p>
                    </div>
                )}
                {!loading && error && (
                    <div className="dv-state dv-state--error">
                        <RiErrorWarningLine size={22} />
                        <p className="dv-state-title">差异报告加载失败</p>
                        <p className="dv-state-hint">
                            {String((error as Error)?.message ?? error)}
                        </p>
                        <p className="dv-state-hint">请确认文件仍然存在，或重新运行一次生成。</p>
                    </div>
                )}
                {!loading && !error && report && (
                    <>
                        <ReportSummary report={report} />
                        <div className="dv-body">
                            <aside className="dv-sidebar">
                                <div className="dv-sidebar-top">
                                    <div className="dv-mode-switch" role="tablist" aria-label="查看范围">
                                        <button
                                            type="button"
                                            role="tab"
                                            aria-selected={mode === 'tables'}
                                            className={`dv-mode-btn ${mode === 'tables' ? 'is-active' : ''}`}
                                            onClick={() => setMode('tables')}
                                        >
                                            表差异
                                            <span className="dv-mode-count">{diffTableCount}</span>
                                        </button>
                                        <button
                                            type="button"
                                            role="tab"
                                            aria-selected={mode === 'objects'}
                                            className={`dv-mode-btn ${mode === 'objects' ? 'is-active' : ''}`}
                                            onClick={() => setMode('objects')}
                                        >
                                            schema 对象
                                            <span className="dv-mode-count">{objects.length}</span>
                                        </button>
                                    </div>

                                    {mode === 'tables' && (
                                        <>
                                            <label className="dv-search">
                                                <RiSearchLine size={14} />
                                                <input
                                                    value={search}
                                                    onChange={(event) => setSearch(event.target.value)}
                                                    placeholder="筛选表名"
                                                    aria-label="筛选表名"
                                                />
                                            </label>
                                            <div className="dv-filter-row">
                                                <button
                                                    type="button"
                                                    className={`dv-filter-btn ${
                                                        effectiveFilter === 'diff' ? 'is-active' : ''
                                                    }`}
                                                    disabled={!hasAnyTableDiff}
                                                    onClick={() => setTableFilter('diff')}
                                                >
                                                    有差异 {diffTableCount}
                                                </button>
                                                <button
                                                    type="button"
                                                    className={`dv-filter-btn ${
                                                        effectiveFilter === 'all' ? 'is-active' : ''
                                                    }`}
                                                    onClick={() => setTableFilter('all')}
                                                >
                                                    全部 {tables.length}
                                                </button>
                                            </div>
                                        </>
                                    )}
                                </div>

                                <div className="dv-sidebar-list dv-scroll">
                                    {mode === 'tables' ? (
                                        filteredTables.length > 0 ? (
                                            filteredTables.map((table) => {
                                                const st = structureChangeCount(table)
                                                const dt = dataTotals(table)
                                                const active =
                                                    mode === 'tables' && currentTable?.name === table.name
                                                return (
                                                    <button
                                                        type="button"
                                                        key={table.name}
                                                        className={`dv-nav-item ${active ? 'is-active' : ''}`}
                                                        onClick={() => {
                                                            setMode('tables')
                                                            setSelectedTable(table.name)
                                                        }}
                                                        title={table.name}
                                                    >
                                                        <span className="dv-nav-name">{table.name}</span>
                                                        <span className="dv-nav-meta">
                                                            {st > 0 && (
                                                                <span className="dv-nav-chip dv-tone--mod">
                                                                    结构 {st}
                                                                </span>
                                                            )}
                                                            {dt.inserted > 0 && (
                                                                <span className="dv-nav-num dv-tone--add">
                                                                    新增 {dt.inserted}
                                                                </span>
                                                            )}
                                                            {dt.modified > 0 && (
                                                                <span className="dv-nav-num dv-tone--mod">
                                                                    更新 {dt.modified}
                                                                </span>
                                                            )}
                                                            {dt.deleted > 0 && (
                                                                <span className="dv-nav-num dv-tone--del">
                                                                    删除 {dt.deleted}
                                                                </span>
                                                            )}
                                                            {dt.fullOverwrite && (
                                                                <span className="dv-nav-chip dv-tone--mod">
                                                                    全量覆盖
                                                                </span>
                                                            )}
                                                            {(table.customHandlers?.length ?? 0) > 0 && (
                                                                <span className="dv-nav-chip dv-chip--muted">
                                                                    自定义
                                                                </span>
                                                            )}
                                                            {st === 0 &&
                                                                dt.inserted === 0 &&
                                                                dt.modified === 0 &&
                                                                dt.deleted === 0 &&
                                                                !dt.fullOverwrite &&
                                                                (table.customHandlers?.length ?? 0) === 0 && (
                                                                    <span className="dv-nav-chip dv-chip--muted">
                                                                        无差异
                                                                    </span>
                                                                )}
                                                        </span>
                                                    </button>
                                                )
                                            })
                                        ) : (
                                            <div className="dv-sidebar-empty">
                                                {tables.length === 0 ? '本次运行没有记录表差异' : '没有符合条件的表'}
                                            </div>
                                        )
                                    ) : objectEntries.length > 0 ? (
                                        objectGroups.map((group) => (
                                            <div className="dv-nav-group" key={group.kind}>
                                                <div className="dv-group-label">
                                                    {OBJECT_KIND_LABEL[group.kind] ?? group.kind}
                                                    <span>{group.items.length}</span>
                                                </div>
                                                {group.items.map((entry) => (
                                                    <ObjectNavItem
                                                        key={entry.index}
                                                        entry={entry}
                                                        active={
                                                            mode === 'objects' &&
                                                            currentObjectEntry?.index === entry.index
                                                        }
                                                        onSelect={() => {
                                                            setMode('objects')
                                                            setSelectedObject(entry.index)
                                                        }}
                                                    />
                                                ))}
                                            </div>
                                        ))
                                    ) : (
                                        <div className="dv-sidebar-empty">没有 schema 对象差异</div>
                                    )}
                                </div>
                            </aside>

                            <main className="dv-main">
                                {mode === 'tables' ? (
                                    currentTable ? (
                                        <>
                                            <div className="dv-main-head">
                                                <h2 className="dv-table-title">{currentTable.name}</h2>
                                                <TableMetaChips table={currentTable} />
                                            </div>
                                            {detailTabs.length > 1 && (
                                                <Tabs
                                                    value={activeDetailTab}
                                                    onChange={(value) => {
                                                        if (value === 'structure' || value === 'data') {
                                                            setDetailTab(value)
                                                        }
                                                    }}
                                                >
                                                    <Tabs.List>
                                                        {currentTable.structure && (
                                                            <Tabs.Tab
                                                                value="structure"
                                                                rightSection={
                                                                    <Badge
                                                                        size="xs"
                                                                        variant="light"
                                                                        color="gray"
                                                                        radius="sm"
                                                                        tt="none"
                                                                        fw={400}
                                                                    >
                                                                        {structureChangeCount(currentTable)}
                                                                    </Badge>
                                                                }
                                                            >
                                                                结构
                                                            </Tabs.Tab>
                                                        )}
                                                        {currentTable.data && (
                                                            <Tabs.Tab
                                                                value="data"
                                                                rightSection={
                                                                    <Badge
                                                                        size="xs"
                                                                        variant="light"
                                                                        color="gray"
                                                                        radius="sm"
                                                                        tt="none"
                                                                        fw={400}
                                                                    >
                                                                        {tableDataHint}
                                                                    </Badge>
                                                                }
                                                            >
                                                                数据
                                                            </Tabs.Tab>
                                                        )}
                                                    </Tabs.List>
                                                </Tabs>
                                            )}
                                            <div className="dv-main-scroll dv-scroll">
                                                {currentTable.customHandlers &&
                                                    currentTable.customHandlers.length > 0 && (
                                                        <div className="dv-notice dv-notice--muted dv-notice--block">
                                                            <span>
                                                                该表部分环节由拦截器脚本生成：
                                                                {currentTable.customHandlers
                                                                    .map((h) => `${h.phase} / ${h.interceptor}`)
                                                                    .join('、')}
                                                                ，无结构化差异
                                                            </span>
                                                        </div>
                                                    )}
                                                {activeDetailTab === 'structure' && currentTable.structure && (
                                                    <StructureDiffView
                                                        structure={currentTable.structure}
                                                        devInfo={devDatabase}
                                                        testInfo={testDatabase}
                                                    />
                                                )}
                                                {activeDetailTab === 'data' && currentTable.data && (
                                                    <DataDiffView
                                                        key={`${filename}:${currentTable.name}:${report.generatedAt}`}
                                                        data={currentTable.data}
                                                    />
                                                )}
                                            </div>
                                        </>
                                    ) : (
                                        <div className="dv-main-scroll dv-scroll">
                                            <EmptyState
                                                title={
                                                    tables.length === 0
                                                        ? '本次运行没有记录表差异'
                                                        : '没有符合条件的表'
                                                }
                                                hint={
                                                    tables.length === 0
                                                        ? '检查本次配置是否包含 structure / data 表'
                                                        : search.trim()
                                                          ? '调整筛选关键词，或切换到全部表'
                                                          : '切换到“全部”可查看对比过但没有差异的表'
                                                }
                                                action={
                                                    tables.length > 0 ? (
                                                        <button
                                                            type="button"
                                                            className="dv-btn"
                                                            onClick={() => {
                                                                setSearch('')
                                                                setTableFilter('all')
                                                            }}
                                                        >
                                                            清除筛选
                                                        </button>
                                                    ) : undefined
                                                }
                                            />
                                        </div>
                                    )
                                ) : (
                                    <>
                                        <div className="dv-main-head">
                                            <h2 className="dv-table-title">schema 对象</h2>
                                            <div className="dv-table-stats">
                                                {currentObjectEntry && (
                                                    <ChangeTag change={currentObjectEntry.obj.change} />
                                                )}
                                            </div>
                                        </div>
                                        <div className="dv-main-scroll dv-scroll">
                                            {currentObjectEntry ? (
                                                <ObjectDetail
                                                    key={currentObjectEntry.index}
                                                    object={currentObjectEntry.obj}
                                                    dark={theme === 'dark'}
                                                    devInfo={devDatabase}
                                                    testInfo={testDatabase}
                                                />
                                            ) : (
                                                <EmptyState
                                                    title="没有 schema 对象差异"
                                                    hint="函数、存储过程、视图、序列与触发器均与 dev 一致"
                                                />
                                            )}
                                            <CustomHandledList items={report.customHandled} />
                                        </div>
                                    </>
                                )}
                            </main>
                        </div>
                    </>
                )}
            </div>
        </Modal>
    )
}
