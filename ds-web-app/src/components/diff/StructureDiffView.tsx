import type { ReactNode } from 'react'
import {
    Alert,
    Badge,
    Box,
    Group,
    Paper,
    Stack,
    Table,
    Text,
} from '@mantine/core'
import { RiErrorWarningLine } from '@remixicon/react'
import { getDatabaseDisplay, hasDatabaseInfo } from '@/components/DatabaseSummary'
import type { Database } from '@/store/scene'
import {
    CHANGE_META,
    EmptyState,
    FIELD_LABEL,
    STRUCTURE_ITEM_LABEL,
    columnEntries,
    foreignKeyEntries,
    indexEntries,
    type DiffTone,
    type FieldEntry,
} from './primitives'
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

interface StructureRow {
    key: string
    tone: DiffTone
    field?: {
        name: string
        changeLabel: string
    }
    attr: string
    dev?: string | null
    test?: string | null
}

const TONE_COLOR: Record<DiffTone, string> = {
    add: 'green',
    mod: 'yellow',
    del: 'red',
    muted: 'gray',
}

const MONO_FONT = 'var(--mantine-font-family-monospace)'

function renderHighlightedValue(
    value: string,
    other: string | null | undefined,
    highlightBg: string,
): ReactNode {
    if (typeof other !== 'string' || other === value) return value
    const tokens = value.split(/(\d+)/)
    const otherTokens = other.split(/(\d+)/)
    if (tokens.length !== otherTokens.length) return value
    for (let i = 0; i < tokens.length; i++) {
        if (!/^\d+$/.test(tokens[i]) && tokens[i] !== otherTokens[i]) return value
    }
    return tokens.map((token, index) => {
        if (/^\d+$/.test(token) && token !== otherTokens[index]) {
            return (
                <Text
                    key={index}
                    span
                    fw={700}
                    style={{
                        fontFamily: 'inherit',
                        fontSize: 'inherit',
                        lineHeight: 'inherit',
                        backgroundColor: highlightBg,
                        color: '#fff',
                        borderRadius: 3,
                        padding: '0 3px',
                        margin: '0 -1px',
                    }}
                >
                    {token}
                </Text>
            )
        }
        return token
    })
}

function StructureValue({
    tone,
    value,
    other,
}: {
    tone: 'base' | 'target'
    value?: string | null
    other?: string | null
}) {
    const color = tone === 'base' ? 'blue' : 'violet'
    const empty = value === undefined || value === null || value === ''
    return (
        <Box
            px={8}
            py={5}
            style={{
                backgroundColor: `var(--mantine-color-${color}-light)`,
                color: `var(--mantine-color-${color}-light-color)`,
                border: `1px solid color-mix(in srgb, var(--mantine-color-${color}-5) 22%, transparent)`,
                borderRadius: 7,
                fontFamily: MONO_FONT,
                fontSize: 11.5,
                lineHeight: 1.45,
                whiteSpace: 'nowrap',
                overflow: 'hidden',
                textOverflow: 'ellipsis',
            }}
            title={!empty && typeof value === 'string' ? value : undefined}
        >
            {empty ? (
                <Text span ff="monospace" c="dimmed">
                    —
                </Text>
            ) : (
                renderHighlightedValue(
                    value,
                    other,
                    tone === 'base'
                        ? 'var(--mantine-color-blue-6)'
                        : 'var(--mantine-color-violet-5)',
                )
            )}
        </Box>
    )
}

function StructureTable({
    firstLabel,
    rows,
    devName,
    testName,
}: {
    firstLabel: string
    rows: StructureRow[]
    devName: string
    testName: string
}) {
    return (
        <Paper
            withBorder
            shadow="none"
            radius="md"
            className="dv-struct-card"
            style={{ overflow: 'hidden', boxShadow: 'none' }}
        >
            <Table
                className="dv-struct-table"
                layout="fixed"
                stickyHeader
                highlightOnHover
                horizontalSpacing="xs"
                verticalSpacing="xs"
                style={{ fontSize: 12 }}
            >
                <Table.Thead>
                    <Table.Tr>
                        <Table.Th style={{ width: '26%' }}>
                            <Text size="xs" c="dimmed" fw={500}>
                                {firstLabel}
                            </Text>
                        </Table.Th>
                        <Table.Th style={{ width: '10%' }}>
                            <Text size="xs" c="dimmed" fw={500}>
                                属性
                            </Text>
                        </Table.Th>
                        <Table.Th>
                            <Group gap={6} wrap="nowrap">
                                <Box w={8} h={8} bg="blue.5" style={{ borderRadius: 2, flexShrink: 0 }} />
                                <Text size="xs" c="blue.4" fw={500}>
                                    基准{' '}
                                    <Text span c="dimmed" fw={400}>
                                        {devName}
                                    </Text>
                                </Text>
                            </Group>
                        </Table.Th>
                        <Table.Th style={{ width: 20 }} />
                        <Table.Th>
                            <Group gap={6} wrap="nowrap">
                                <Box w={8} h={8} bg="violet.5" style={{ borderRadius: 2, flexShrink: 0 }} />
                                <Text size="xs" c="violet.4" fw={500}>
                                    目标{' '}
                                    <Text span c="dimmed" fw={400}>
                                        {testName}
                                    </Text>
                                </Text>
                            </Group>
                        </Table.Th>
                    </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                    {rows.map((row) => {
                        const color = TONE_COLOR[row.tone] ?? 'gray'
                        return (
                            <Table.Tr key={row.key}>
                                <Table.Td
                                    style={{
                                        borderLeft: `3px solid var(--mantine-color-${color}-5)`,
                                    }}
                                >
                                    {row.field && (
                                        <Group gap={8} wrap="nowrap" align="center">
                                            <Text
                                                size="xs"
                                                fw={600}
                                                truncate
                                                title={row.field.name}
                                                style={{ minWidth: 0, fontFamily: MONO_FONT }}
                                            >
                                                {row.field.name}
                                            </Text>
                                            <Badge
                                                size="xs"
                                                variant="light"
                                                color={color}
                                                radius="sm"
                                                tt="none"
                                                fw={500}
                                                style={{ flexShrink: 0 }}
                                            >
                                                {row.field.changeLabel}
                                            </Badge>
                                        </Group>
                                    )}
                                </Table.Td>
                                <Table.Td>
                                    <Text size="xs" c="dimmed">
                                        {row.attr}
                                    </Text>
                                </Table.Td>
                                <Table.Td>
                                    <StructureValue tone="base" value={row.dev} other={row.test} />
                                </Table.Td>
                                <Table.Td>
                                    <Text size="xs" c="dimmed" ta="center">
                                        →
                                    </Text>
                                </Table.Td>
                                <Table.Td>
                                    <StructureValue tone="target" value={row.test} other={row.dev} />
                                </Table.Td>
                            </Table.Tr>
                        )
                    })}
                </Table.Tbody>
            </Table>
        </Paper>
    )
}

function buildRows<D>(item: ChangeLike<D>, entries: (def: D) => FieldEntry[]): StructureRow[] {
    const tone = CHANGE_META[item.change]?.tone ?? 'muted'
    const changeLabel = CHANGE_META[item.change]?.label ?? item.change
    const fieldOf = (index: number) =>
        index === 0 ? { name: item.name, changeLabel } : undefined

    if (item.change === 'modified' && item.dev && item.test) {
        const devEntries = entries(item.dev)
        const testEntries = entries(item.test)
        const devMap = new Map(devEntries.map((e) => [e.key, e.value]))
        const testMap = new Map(testEntries.map((e) => [e.key, e.value]))
        const labelMap = new Map<string, string>()
        devEntries.forEach((e) => labelMap.set(e.key, e.label))
        testEntries.forEach((e) => labelMap.set(e.key, e.label))
        const keys =
            item.changedFields.length > 0
                ? item.changedFields
                : devEntries
                      .map((e) => e.key)
                      .filter((key) => (devMap.get(key) ?? '') !== (testMap.get(key) ?? ''))
        const rows = keys.map((key, index) => ({
            key: `${item.name}:${item.change}:${key}:${index}`,
            tone,
            field: fieldOf(index),
            attr: labelMap.get(key) ?? FIELD_LABEL[key] ?? key,
            dev: devMap.get(key),
            test: testMap.get(key),
        }))
        return rows.length > 0
            ? rows
            : [
                  {
                      key: `${item.name}:${item.change}:empty`,
                      tone,
                      field: fieldOf(0),
                      attr: '—',
                  },
              ]
    }

    const def = item.dev ?? item.test
    const fields = def
        ? entries(def).filter((e) => e.key !== 'name' && e.value !== '')
        : []
    if (fields.length === 0) {
        return [
            {
                key: `${item.name}:${item.change}:empty`,
                tone,
                field: fieldOf(0),
                attr: '—',
            },
        ]
    }
    return fields.map((entry, index) => ({
        key: `${item.name}:${item.change}:${entry.key}:${index}`,
        tone,
        field: fieldOf(index),
        attr: entry.label,
        dev: item.dev ? entry.value : undefined,
        test: item.test ? entry.value : undefined,
    }))
}

function StructureSection<D extends DefinitionLike>({
    title,
    changes,
    entries,
    devName,
    testName,
}: {
    title: string
    changes: ChangeLike<D>[]
    entries: (def: D) => FieldEntry[]
    devName: string
    testName: string
}) {
    if (changes.length === 0) return null
    const counts = { added: 0, modified: 0, removed: 0 }
    changes.forEach((c) => {
        if (c.change === 'added') counts.added++
        else if (c.change === 'modified') counts.modified++
        else if (c.change === 'removed') counts.removed++
    })
    const rows = changes.flatMap((item) => buildRows(item, entries))
    return (
        <Stack gap="xs">
            <Group gap="xs" align="baseline">
                <Text size="xs" fw={500}>
                    {title}
                </Text>
                <Text size="xs" c="dimmed">
                    {changes.length} 处
                </Text>
                {counts.added > 0 && (
                    <Text size="xs" c="green.5">
                        新增 {counts.added}
                    </Text>
                )}
                {counts.modified > 0 && (
                    <Text size="xs" c="yellow.5">
                        修改 {counts.modified}
                    </Text>
                )}
                {counts.removed > 0 && (
                    <Text size="xs" c="red.5">
                        删除 {counts.removed}
                    </Text>
                )}
            </Group>
            <StructureTable
                firstLabel={title}
                rows={rows}
                devName={devName}
                testName={testName}
            />
        </Stack>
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
    const devName =
        devInfo && hasDatabaseInfo(devInfo)
            ? `dev · ${getDatabaseDisplay(devInfo).databaseName}`
            : 'dev'
    const testName =
        testInfo && hasDatabaseInfo(testInfo)
            ? `test · ${getDatabaseDisplay(testInfo).databaseName}`
            : 'test'

    const commentRows: StructureRow[] = structure.comment?.changed
        ? [
              {
                  key: 'comment:modified',
                  tone: 'mod',
                  field: { name: '表注释', changeLabel: '修改' },
                  attr: '注释',
                  dev: structure.comment.dev,
                  test: structure.comment.test,
              },
          ]
        : []

    return (
        <Stack gap="md">
            {!structure.existsInTest && (
                <Alert
                    color="yellow"
                    variant="light"
                    radius="md"
                    p="xs"
                    icon={<RiErrorWarningLine size={16} />}
                >
                    <Text size="xs">
                        test 端不存在该表，按 dev 端结构
                        {structure.comparedItems.includes('basic')
                            ? '生成建表语句（表内字段、索引、外键均为新增）'
                            : '缺少 basic 对比项，不会生成建表语句'}
                    </Text>
                </Alert>
            )}

            {structure.comment?.changed && (
                <Stack gap="xs">
                    <Group gap="xs" align="baseline">
                        <Text size="xs" fw={500}>
                            表注释
                        </Text>
                        <Text size="xs" c="dimmed">
                            1 处
                        </Text>
                    </Group>
                    <StructureTable
                        firstLabel="字段"
                        rows={commentRows}
                        devName={devName}
                        testName={testName}
                    />
                </Stack>
            )}

            <StructureSection
                title="字段"
                changes={structure.columns}
                entries={columnEntries}
                devName={devName}
                testName={testName}
            />
            <StructureSection
                title="索引"
                changes={structure.indexes}
                entries={indexEntries}
                devName={devName}
                testName={testName}
            />
            <StructureSection
                title="外键"
                changes={structure.foreignKeys}
                entries={foreignKeyEntries}
                devName={devName}
                testName={testName}
            />

            {!hasChanges && <EmptyState title="此表结构无差异" hint="字段、索引与外键均与 dev 一致" />}

            {structure.comparedItems.length > 0 && (
                <Group gap="xs" align="center">
                    <Text size="xs" c="dimmed">
                        本次对比范围
                    </Text>
                    {structure.comparedItems.map((item) => (
                        <Badge
                            key={item}
                            variant="default"
                            radius="xl"
                            size="xs"
                            tt="none"
                            fw={400}
                        >
                            {STRUCTURE_ITEM_LABEL[item] ?? item}
                        </Badge>
                    ))}
                </Group>
            )}
        </Stack>
    )
}
