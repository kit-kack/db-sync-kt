import { Fieldset, Stack } from '@mantine/core'
import type { DynamicTableItem } from '@/utils/scene/configuration-def'
import { TableItem } from './TableItem'

export interface GroupedTableListItem {
    tableName: string
    tableComment?: string
    disabled?: boolean
    structure?: boolean
    data?: boolean
    notInDb?: boolean
    group?: string
    conf?: object
}

export interface GroupedTableListProps {
    columns: GroupedTableListItem[]
    selectedTableNames: Set<string>
    structureAutoCheck?: boolean
    onSelect: (tableName: string, e: React.MouseEvent) => void
    onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
}

export function GroupedTableList(props: GroupedTableListProps) {
    const {
        columns,
        selectedTableNames,
        structureAutoCheck,
        onSelect,
        onUpdateDynamicTableItem,
        onEditConf,
        onRemoveTable,
    } = props

    const grouped = new Map<string, GroupedTableListItem[]>()
    const ungrouped: GroupedTableListItem[] = []

    for (const item of columns) {
        if (item.group) {
            if (!grouped.has(item.group)) {
                grouped.set(item.group, [])
            }
            grouped.get(item.group)!.push(item)
        } else {
            ungrouped.push(item)
        }
    }

    const groupEntries = Array.from(grouped.entries())
    groupEntries.sort((a, b) => a[0].localeCompare(b[0]))

    return (
        <Stack gap={0}>
            {groupEntries.map(([groupName, items]) => (
                <Fieldset
                    legend={groupName}
                    key={groupName}
                    py={1}
                    px={8}
                    mb={4}
                    classNames={{
                        root: 'bg-[#d4d4d840]! border-[#d4d4d810]! dark:bg-[#52525b40]! dark:border-[#52525b10]!',
                        legend: 'text-[var(--mantine-color-primary-6)] dark:text-[var(--mantine-color-primary-3)]',
                    }}
                >
                    {items.map((item) => (
                        <TableItem
                            key={item.tableName}
                            {...item}
                            structureAutoCheck={structureAutoCheck}
                            selected={selectedTableNames.has(item.tableName)}
                            onSelect={onSelect}
                            onUpdateDynamicTableItem={onUpdateDynamicTableItem}
                            onEditConf={onEditConf}
                            onRemoveTable={onRemoveTable}
                        />
                    ))}
                </Fieldset>
            ))}
            {ungrouped.map((item) => (
                <TableItem
                    key={item.tableName}
                    {...item}
                    structureAutoCheck={structureAutoCheck}
                    selected={selectedTableNames.has(item.tableName)}
                    onSelect={onSelect}
                    onUpdateDynamicTableItem={onUpdateDynamicTableItem}
                    onEditConf={onEditConf}
                    onRemoveTable={onRemoveTable}
                />
            ))}
        </Stack>
    )
}
