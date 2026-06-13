import {
    ActionIcon,
    Card,
    Center,
    Checkbox,
    Chip,
    Group,
    ScrollArea,
    SegmentedControl,
    Select,
    Stack,
    Text,
    ThemeIcon,
    Tooltip,
} from '@mantine/core'
import { useAtom, useAtomValue } from 'jotai'
import { useMemo, useRef, useState } from 'react'
import {
    type DynamicTableItem,
    type Generate,
    type TableItem,
    type YamlListItem,
} from '@/utils/scene/configuration-def'
import {
    RiArrowRightSLine,
    RiCloseLine,
    RiEyeLine,
    RiEyeOffLine,
    RiSendToBack,
    RiSwap2Fill,
} from '@remixicon/react'
import { $nowRuntimeConf } from '@/store/scene'
import { $theme } from '@/store/ui'
import { useFetchTableList } from '../hooks/useFetchTableList'
import { showModal } from '@/utils/showModal'
import { TableConfModal } from './TableConfModal'

interface VisualTableColumns {
    disabled?: boolean
    tableName: string
    tableComment?: string
    structure?: boolean
    data?: boolean
    rules?: YamlListItem<any>[]
    notInDb?: boolean
}

function getBorderColor(item: VisualTableColumns): string | undefined {
    if (item.disabled) {
        return
    }
    if (item.data) {
        if (item.structure) {
            return 'green'
        }
        return 'cyan'
    } else if (item.structure) {
        return 'cyan'
    }
}

function getCardBackground(item: VisualTableColumns): string | undefined {
    if (item.disabled) {
        return 'var(--mantine-primary-color-light-hover)'
    }
    if (item.structure || item.data) {
        return 'var(--mantine-primary-color-light)'
    }
    return undefined
}

function TableItem(
    props: VisualTableColumns & {
        onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void
        onEditConf: (tableName: string) => void
        onRemoveTable: (tableName: string) => void
    },
) {
    return (
        <Card
            withBorder
            p="xs"
            mb={4}
            shadow="xs"
            style={{
                backgroundColor: getCardBackground(props),
            }}
        >
            <Group justify="space-between">
                <Group gap="xs">
                    <ActionIcon
                        variant="subtle"
                        onClick={() => {
                            props.onUpdateDynamicTableItem(props.tableName, {
                                disabled: !props.disabled,
                            })
                        }}
                    >
                        {props.disabled ? (
                            <RiEyeOffLine color="var(--ai-color)" size={16} />
                        ) : (
                            <RiEyeLine color="var(--ai-color)" size={16} />
                        )}
                    </ActionIcon>
                    <Tooltip label={props.tableComment || '无注释'} disabled={!props.tableComment}>
                        <Text c={props.notInDb ? 'red' : props.disabled ? 'dimmed' : undefined}>
                            {props.tableName}
                        </Text>
                    </Tooltip>
                    {props.notInDb && (
                        <ActionIcon
                            variant="transparent"
                            onClick={() => props.onRemoveTable(props.tableName)}
                        >
                            <RiCloseLine color="var(--ai-color)" size={16} />
                        </ActionIcon>
                    )}
                </Group>
                <Group gap="xs">
                    <Chip
                        size="xs"
                        checked={props.structure}
                        onClick={() =>
                            props.onUpdateDynamicTableItem(props.tableName, {
                                structure: !props.structure,
                            })
                        }
                    >
                        结构
                    </Chip>
                    <Chip
                        size="xs"
                        checked={props.data}
                        onClick={() =>
                            props.onUpdateDynamicTableItem(props.tableName, { data: !props.data })
                        }
                    >
                        数据
                    </Chip>

                    <ActionIcon
                        variant="subtle"
                        size="xs"
                        onClick={() => props.onEditConf(props.tableName)}
                    >
                        <RiArrowRightSLine size={16} color="var(--ai-color)" />
                    </ActionIcon>
                </Group>
            </Group>
        </Card>
    )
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

/**
 * @deprecated 未实现
 */
export function VisualEditor() {
    const [runtimeConf, setRuntimeConf] = useAtom($nowRuntimeConf)
    const { tableList } = useFetchTableList()
    const theme = useAtomValue($theme)

    // function toggleTableItemDisabled(tableName: string) {
    //     const existing = data.find((item) => item.tableName === tableName)
    //     if (existing) {
    //         existing.disabled = !existing.disabled
    //     }
    // }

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

    const [collapsed, setCollapsed] = useState(true)
    const [hovered, setHovered] = useState(false)
    const fixedOrderRef = useRef<string[]>([])

    function updateDynamicTableItem(tableName: string, property: Partial<DynamicTableItem>) {
        const dynamicMap = runtimeConf.dynamic || {}
        const item = dynamicMap[tableName]
        setRuntimeConf({
            ...runtimeConf,
            dynamic: { ...dynamicMap, [tableName]: { ...item, ...property } },
        })
    }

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
        delete dynamicMap[tableName]
        setRuntimeConf({
            ...runtimeConf,
            dynamic: { ...dynamicMap },
        })
    }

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
                notInDb: hasRuntimeInfo && !dbTableMap.has(tableName),
            }
        })

        if (fixedOrderRef.current.length === 0 && list.length > 0) {
            list.sort((a, b) => {
                const scopeA = a.structure || a.data ? 2 : 1
                const scopeB = b.structure || b.data ? 2 : 1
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
    }, [tableList, runtimeConf])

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
                    <Group
                        grow={!collapsed}
                        style={{ transition: 'all 0.35s cubic-bezier(0.4, 0, 0.2, 1)' }}
                    >
                        <SegmentedControl
                            data={PRESET_SYNC_WAY_LIST}
                            withItemsBorders={false}
                            classNames={{
                                indicator:
                                    getGenerateConf('table-data-sync') == 'full'
                                        ? 'bg-[var(--mantine-color-orange-light)]!'
                                        : 'bg-[var(--mantine-color-green-light)]!',
                            }}
                            value={getGenerateConf('table-data-sync') || 'diff'}
                            onChange={(value) => {
                                saveGenerateConf('table-data-sync', value)
                            }}
                        />

                        {collapsed &&
                            (() => {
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
                            <Checkbox label="SQL文件拆分" defaultChecked />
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
                            <Checkbox label="显式转换" defaultChecked />
                        </div>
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
                                { value: 'update', label: 'update语句' },
                                { value: 'insert', label: '转换为delete+insert语句' },
                            ]}
                            value={getGenerateConf('update-statement') || 'update'}
                            onChange={(value) => {
                                saveGenerateConf('update-statement', value)
                            }}
                        />
                    </Group>
                </Stack>
            </Card>
            <div style={{ flex: 1, minHeight: 0 }}>
                <ScrollArea h="100%" offsetScrollbars type="always">
                    {columns.map((item) => (
                        <TableItem
                            key={item.tableName}
                            {...item}
                            onUpdateDynamicTableItem={updateDynamicTableItem}
                            onEditConf={handleEditConf}
                            onRemoveTable={handleRemoveTable}
                        />
                    ))}
                </ScrollArea>
            </div>
        </div>
    )
}
