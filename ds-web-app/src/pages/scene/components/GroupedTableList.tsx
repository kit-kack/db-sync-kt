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
}

export interface GroupedTableListProps {
    columns: GroupedTableListItem[]
    selectedTableNames: Set<string>
    onSelect: (tableName: string, e: React.MouseEvent) => void
    onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void
    onEditConf: (tableName: string) => void
    onRemoveTable: (tableName: string) => void
}

function sortByTableName(a: GroupedTableListItem, b: GroupedTableListItem): number {
    return a.tableName.localeCompare(b.tableName)
}

export function GroupedTableList(props: GroupedTableListProps) {
    const {
        columns,
        selectedTableNames,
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
    groupEntries.forEach(([, items]) => items.sort(sortByTableName))
    ungrouped.sort(sortByTableName)

    return (
        <Stack gap="sm">
            {groupEntries.map(([groupName, items]) => (
                <Fieldset legend={groupName} key={groupName}>
                    {items.map((item) => (
                        <TableItem
                            key={item.tableName}
                            {...item}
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
