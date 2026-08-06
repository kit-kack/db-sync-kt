import type { DynamicTableItem } from '@/utils/scene/configuration-def'
import { ActionIcon, Card, Chip, Group, Text } from '@mantine/core'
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
    structureAutoCheck?: boolean
    onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
    onSelect?: (tableName: string, e: React.MouseEvent) => void
}

function getCardBackground(
    item: Pick<TableItemProps, 'disabled' | 'structure' | 'data' | 'selected'>,
): string | undefined {
    if (item.selected) {
        return 'var(--mantine-color-blue-light)'
    }
    if (item.structure || item.data) {
        return void 0
    }
    return 'transparent'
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
        structureAutoCheck,
        onUpdateDynamicTableItem,
        onEditConf,
        onRemoveTable,
        onSelect,
    } = props

    const structureChecked = structureAutoCheck ? true : structure
    const structureDisabled = structureAutoCheck ? true : disabled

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
            bd="none"
            style={{
                backgroundColor: getCardBackground({ disabled, structure, data, selected }),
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
                    <Text truncate="end" size="xs" className="max-w-[40vw]">
                        <Text
                            component="span"
                            size="md"
                            fw={500}
                            td={disabled ? 'line-through' : void 0}
                            c={notInDb ? 'red' : disabled ? 'dimmed' : void 0}
                        >
                            {tableName}
                        </Text>
                        {tableComment && (
                            <Text component="span" c="dimmed">
                                &nbsp;&nbsp;&nbsp;&nbsp;
                                {tableComment}
                            </Text>
                        )}
                    </Text>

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
                        checked={structureChecked}
                        disabled={structureDisabled}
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
                        disabled={disabled}
                        onClick={(e) => {
                            if (disabled) {
                                return
                            }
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
                            if (disabled) {
                                return
                            }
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
