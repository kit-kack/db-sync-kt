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
    convertTableItemToPair,
    type Generate,
    type TableItem,
    type YamlListItem,
} from '@/utils/scene/configuration-def'
import {
    RiArrowRightSLine,
    RiDiscFill,
    RiEyeLine,
    RiEyeOffLine,
    RiStockFill,
} from '@remixicon/react'
import { $nowRuntimeConf } from '@/store/scene'
import { $theme } from '@/store/ui'
import { useFetchTableList } from '../hooks/useFetchTableList'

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

function TableItem(
    props: VisualTableColumns & {
        toggleTableItemDisabled: (tableName: string) => void
        onToggleStructure: (tableName: string) => void
        onToggleData: (tableName: string) => void
    },
) {
    return (
        <Card
            withBorder
            p="xs"
            mb={4}
            shadow="xs"
            style={{
                borderColor: getBorderColor(props),
            }}
        >
            <Group justify="space-between">
                <Group gap="xs">
                    <ActionIcon
                        variant="subtle"
                        onClick={() => {
                            props.toggleTableItemDisabled(props.tableName)
                        }}
                    >
                        {props.disabled ? (
                            <RiEyeLine color="var(--ai-color)" size={16} />
                        ) : (
                            <RiEyeOffLine color="var(--ai-color)" size={16} />
                        )}
                    </ActionIcon>
                    <Tooltip label={props.tableComment || '无注释'} disabled={!props.tableComment}>
                        <Text c={props.notInDb ? 'red' : undefined}>{props.tableName}</Text>
                    </Tooltip>
                </Group>
                <Group gap="xs">
                    <Chip
                        size="xs"
                        checked={props.structure}
                        onClick={() => props.onToggleStructure(props.tableName)}
                    >
                        结构
                    </Chip>
                    <Chip
                        size="xs"
                        checked={props.data}
                        onClick={() => props.onToggleData(props.tableName)}
                    >
                        数据
                    </Chip>

                    <ActionIcon variant="subtle" size="xs">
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
                <ThemeIcon size="xs" variant="light" color="green">
                    <RiDiscFill size={12} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">增量同步</Text>
            </Center>
        ),
    },

    {
        value: 'full',
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="light" color="orange">
                    <RiStockFill size={12} color="var(--ti-color)" />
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

    const [collapsed, setCollapsed] = useState(true)
    const [hovered, setHovered] = useState(false)
    const [disabledTables, setDisabledTables] = useState<Set<string>>(new Set())
    const fixedOrderRef = useRef<string[]>([])

    function toggleTableItemDisabled(tableName: string) {
        setDisabledTables((prev) => {
            const next = new Set(prev)
            if (next.has(tableName)) {
                next.delete(tableName)
            } else {
                next.add(tableName)
            }
            return next
        })
    }

    function toggleStructure(tableName: string) {
        const current = runtimeConf.structure || []
        const hasTable = current.some((item) => {
            const [name] = convertTableItemToPair(item)
            return name === tableName
        })

        setRuntimeConf({
            ...runtimeConf,
            structure: hasTable
                ? current.filter((item) => {
                      const [name] = convertTableItemToPair(item)
                      return name !== tableName
                  })
                : [...current, tableName],
        })
    }

    function toggleData(tableName: string) {
        const current = runtimeConf.data || []
        const hasTable = current.some((item) => {
            const [name] = convertTableItemToPair(item)
            return name === tableName
        })

        setRuntimeConf({
            ...runtimeConf,
            data: hasTable
                ? current.filter((item) => {
                      const [name] = convertTableItemToPair(item)
                      return name !== tableName
                  })
                : [...current, tableName],
        })
    }

    const columns = useMemo(() => {
        const runtimeMap = new Map<string, { structure: boolean; data: boolean }>()

        runtimeConf.structure?.forEach((item) => {
            const [name] = convertTableItemToPair(item)
            if (name) {
                const existing = runtimeMap.get(name) || { structure: false, data: false }
                existing.structure = true
                runtimeMap.set(name, existing)
            }
        })

        runtimeConf.data?.forEach((item) => {
            const [name] = convertTableItemToPair(item)
            if (name) {
                const existing = runtimeMap.get(name) || { structure: false, data: false }
                existing.data = true
                runtimeMap.set(name, existing)
            }
        })

        const dbTableMap = new Map(tableList.map((t) => [t.tableName, t.tableComment]))
        const allNames = new Set<string>(dbTableMap.keys())
        runtimeMap.forEach((_, name) => allNames.add(name))

        const list = Array.from(allNames).map((name) => {
            const runtimeInfo = runtimeMap.get(name)
            const hasRuntimeInfo = !!runtimeInfo

            return {
                tableName: name,
                tableComment: dbTableMap.get(name),
                structure: runtimeInfo?.structure,
                data: runtimeInfo?.data,
                notInDb: hasRuntimeInfo && !dbTableMap.has(name),
                disabled: disabledTables.has(name),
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
    }, [tableList, runtimeConf, disabledTables])

    return (
        <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
            <Card
                withBorder
                p={collapsed ? 'xs' : 'md'}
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
                            value={
                                (runtimeConf.generate?.[
                                    'table-data-sync'
                                ] as Generate['table-data-sync']) || 'diff'
                            }
                            onChange={(value) => {
                                setRuntimeConf({
                                    ...runtimeConf,
                                    generate: {
                                        ...runtimeConf.generate,
                                        'table-data-sync': value as Generate['table-data-sync'],
                                    },
                                })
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
                                checked={runtimeConf.generate?.['include-schema'] || false}
                                onChange={(e) => {
                                    setRuntimeConf({
                                        ...runtimeConf,
                                        generate: {
                                            ...runtimeConf.generate,
                                            'include-schema': e.target.checked,
                                        },
                                    })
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
                            value={
                                (runtimeConf.generate?.[
                                    'sql-output-style'
                                ] as Generate['sql-output-style']) || 'uppercase'
                            }
                            onChange={(value) => {
                                setRuntimeConf({
                                    ...runtimeConf,
                                    generate: {
                                        ...runtimeConf.generate,
                                        'sql-output-style': value as Generate['sql-output-style'],
                                    },
                                })
                            }}
                        />
                        <Select
                            label="更新语句模式"
                            data={[
                                { value: 'update', label: 'update语句' },
                                { value: 'insert', label: '转换为delete+insert语句' },
                            ]}
                            value={
                                (runtimeConf.generate?.[
                                    'update-statement'
                                ] as Generate['update-statement']) || 'update'
                            }
                            onChange={(value) => {
                                setRuntimeConf({
                                    ...runtimeConf,
                                    generate: {
                                        ...runtimeConf.generate,
                                        'update-statement': value as Generate['update-statement'],
                                    },
                                })
                            }}
                        />
                    </Group>
                </Stack>
            </Card>
            <div style={{ flex: 1, minHeight: 0 }}>
                <ScrollArea h="100%" offsetScrollbars>
                    {columns.map((item) => (
                        <TableItem
                            key={item.tableName}
                            {...item}
                            toggleTableItemDisabled={toggleTableItemDisabled}
                            onToggleStructure={toggleStructure}
                            onToggleData={toggleData}
                        />
                    ))}
                </ScrollArea>
            </div>
        </div>
    )
}
