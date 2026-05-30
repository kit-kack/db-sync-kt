import {
    ActionIcon,
    Card,
    Center,
    Checkbox,
    Chip,
    Group,
    Paper,
    ScrollArea,
    SegmentedControl,
    Select,
    Stack,
    Text,
    ThemeIcon,
} from '@mantine/core'
import { atom, useAtom, useAtomValue } from 'jotai'
import { useState } from 'react'
import {
    convertTableItemToPair,
    type Generate,
    type TableItem,
    type YamlListItem,
} from '@/utils/scene/configuration-def'
import { RiDiscFill, RiEyeLine, RiEyeOffLine, RiStockFill } from '@remixicon/react'
import { $nowRuntimeConf } from '@/store/scene'
import { $theme } from '@/store/ui'

const enum TableScope {
    STRUCTURE,
    DATA,
    ALL,
    NONE,
}

interface VisualTableColumns {
    disabled?: boolean
    tableName: string
    structure?: boolean
    data?: boolean
    scope: TableScope
    rules?: YamlListItem<any>[]
}

const visualTableColumns = atom((get) => {
    const runtimeConf = get($nowRuntimeConf)
    const conf = runtimeConf.conf || []
    const data = runtimeConf.data || []
    const structure = runtimeConf.structure || []

    const map = new Map<string, VisualTableColumns>()

    // conf
    conf.forEach((table) => {
        const pair = convertTableItemToPair(table)
        const tableName = pair[0]
        map.set(tableName, { tableName: tableName, scope: TableScope.NONE, ...pair[1] })
    })

    // data
    data.forEach((table) => {
        const pair = convertTableItemToPair(table)
        const tableName = pair[0]
        let existing = map.get(tableName)
        if (!existing) {
            existing = { tableName: tableName, scope: TableScope.NONE }
        }
        if (existing.scope === TableScope.NONE) {
            existing.scope = TableScope.DATA
        } else if (existing.scope === TableScope.STRUCTURE) {
            existing.scope = TableScope.ALL
        }
        map.set(tableName, existing)
    })

    // structure
    structure.forEach((table) => {
        const pair = convertTableItemToPair(table)
        const tableName = pair[0]
        let existing = map.get(tableName)
        if (!existing) {
            existing = { tableName: tableName, scope: TableScope.NONE }
        }
        if (existing.scope === TableScope.NONE) {
            existing.scope = TableScope.STRUCTURE
        } else if (existing.scope === TableScope.DATA) {
            existing.scope = TableScope.ALL
        }
        map.set(tableName, existing)
    })

    // allDevTables.forEach((table) => {
    //     const tableName = table.tableName
    //     if (!map.has(tableName)) {
    //         map.set(tableName, { tableName: tableName, scope: TableScope.NONE })
    //     }
    // })

    return Array.from(map.values())
})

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
    },
) {
    return (
        <Card
            withBorder
            p="xs"
            mb="xs"
            shadow="xs"
            style={{
                borderColor: getBorderColor(props),
            }}
        >
            <Group>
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
                <Text>{props.tableName}</Text>
                <Chip size="xs" checked={props.structure}>
                    结构
                </Chip>
                <Chip size="xs" checked={props.data}>
                    数据
                </Chip>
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
    const [data] = useAtom(visualTableColumns)
    const theme = useAtomValue($theme)

    function toggleTableItemDisabled(tableName: string) {
        const existing = data.find((item) => item.tableName === tableName)
        if (existing) {
            existing.disabled = !existing.disabled
        }
    }

    const [collapsed, setCollapsed] = useState(true)
    const [hovered, setHovered] = useState(false)

    return (
        <>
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

                        {collapsed && (
                            <div>
                                <Text>32张表</Text>
                            </div>
                        )}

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
            <Paper>
                <ScrollArea h="100%" offsetScrollbars>
                    <Stack>
                        {data.map((item) => (
                            <TableItem
                                key={item.tableName}
                                {...item}
                                toggleTableItemDisabled={toggleTableItemDisabled}
                            />
                        ))}
                    </Stack>
                </ScrollArea>
            </Paper>
        </>
    )
}
