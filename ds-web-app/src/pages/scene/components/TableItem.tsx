import type { DynamicTableItem } from '@/utils/scene/configuration-def'
import { ActionIcon, Card, Chip, Group, Text, Tooltip } from '@mantine/core'
import {
    RiArrowRightDoubleLine,
    RiArrowRightSLine,
    RiCloseLine,
    RiEyeLine,
    RiEyeOffLine,
} from '@remixicon/react'

export interface TableItemProps {
    tableName: string
    tableComment?: string
    disabled?: boolean
    structure?: boolean
    data?: boolean
    notInDb?: boolean
    selected?: boolean
    conf?: object
    onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
    onSelect?: (tableName: string, e: React.MouseEvent) => void
}

function getBorderColor(
    item: Pick<TableItemProps, 'disabled' | 'data' | 'structure' | 'selected'>,
): string | undefined {
    if (item.selected) {
        return 'var(--mantine-color-indigo-outline)'
    }
}

function getCardBackground(
    item: Pick<TableItemProps, 'disabled' | 'structure' | 'data' | 'selected'>,
): string | undefined {
    if (item.selected) {
        return 'var(--mantine-color-indigo-light)'
    }
    if (item.disabled) {
        return 'var(--mantine-cyan-color-light-hover)'
    }
    if (item.structure || item.data) {
        return 'var(--mantine-color-indigo-light)'
    }
}

function stopPropagation(e: React.MouseEvent) {
    e.stopPropagation()
}

export function TableItem(props: TableItemProps) {
    const {
        tableName,
        tableComment,
        disabled,
        structure,
        data,
        notInDb,
        selected,
        onUpdateDynamicTableItem,
        onEditConf,
        onRemoveTable,
        onSelect,
    } = props

    const borderColor = getBorderColor({ disabled, data, structure, selected })

    function handleCardClick(e: React.MouseEvent) {
        onSelect?.(tableName, e)
    }

    return (
        <Card
            withBorder
            p="xs"
            mb={4}
            shadow="xs"
            onClick={handleCardClick}
            style={{
                backgroundColor: getCardBackground({ disabled, structure, data, selected }),
                borderColor,
            }}
        >
            <Group justify="space-between">
                <Group gap="xs">
                    <ActionIcon
                        variant="subtle"
                        onClick={(e) => {
                            stopPropagation(e)
                            onUpdateDynamicTableItem(tableName, { disabled: !disabled })
                        }}
                    >
                        {disabled ? (
                            <RiEyeOffLine color="var(--ai-color)" size={16} />
                        ) : (
                            <RiEyeLine color="var(--ai-color)" size={16} />
                        )}
                    </ActionIcon>
                    <Tooltip label={tableComment || '无注释'} disabled={!tableComment}>
                        <Text c={notInDb ? 'red' : disabled ? 'dimmed' : undefined}>
                            {tableName}
                        </Text>
                    </Tooltip>
                    {notInDb && (
                        <ActionIcon
                            variant="transparent"
                            onClick={(e) => {
                                stopPropagation(e)
                                onRemoveTable(tableName)
                            }}
                        >
                            <RiCloseLine color="var(--ai-color)" size={16} />
                        </ActionIcon>
                    )}
                </Group>
                <Group gap="xs">
                    <Chip
                        size="xs"
                        checked={structure}
                        onClick={(e) => {
                            stopPropagation(e)
                            onUpdateDynamicTableItem(tableName, { structure: !structure })
                        }}
                    >
                        结构
                    </Chip>
                    <Chip
                        size="xs"
                        checked={data}
                        onClick={(e) => {
                            stopPropagation(e)
                            onUpdateDynamicTableItem(tableName, { data: !data })
                        }}
                    >
                        数据
                    </Chip>

                    <ActionIcon
                        variant="subtle"
                        size="xs"
                        onClick={(e) => {
                            stopPropagation(e)
                            onEditConf(tableName)
                        }}
                    >
                        {Object.keys(props.conf || {}).length > 0 ? (
                            <RiArrowRightDoubleLine size={16} color="var(--ai-color)" />
                        ) : (
                            <RiArrowRightSLine size={16} color="var(--ai-color)" />
                        )}
                    </ActionIcon>
                </Group>
            </Group>
        </Card>
    )
}
