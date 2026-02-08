import { $debouncedRuntimeConf, $devAllTables } from '@/store/scene'
import {
    Button,
    Card,
    Center,
    Checkbox,
    Chip,
    Group,
    Paper,
    ScrollArea,
    Select,
    Stack,
    Text,
} from '@mantine/core'
import { ListViewTable } from '@gfazioli/mantine-list-view-table'
import { atom, useAtom } from 'jotai'
import { convertTableItemToPair, type YamlListItem } from '@/utils/scene/configuration-def'
import { Ri24HoursLine } from '@remixicon/react'

const enum TableScope {
    STRUCTURE,
    DATA,
    ALL,
    NONE,
}

interface VisualTableColumns {
    tableName: string
    scope: TableScope
    rules?: YamlListItem<any>[]
}

const visualTableColumns = atom((get) => {
    const runtimeConf = get($debouncedRuntimeConf)
    const allDevTables = get($devAllTables)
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

    allDevTables.forEach((table) => {
        const tableName = table.tableName
        if (!map.has(tableName)) {
            map.set(tableName, { tableName: tableName, scope: TableScope.NONE })
        }
    })

    return Array.from(map.values())
})

/**
 * @deprecated 未实现
 */
export function VisualEditor() {
    const [data] = useAtom(visualTableColumns)

    const activeCellStyle = (row: VisualTableColumns) => ({
        backgroundColor: row.scope === TableScope.NONE ? undefined : 'var(--mantine-color-blue-0)',
    })
    const columns = [
        {
            key: 'tableName',
            title: '表名',
            width: 280,
            cellStyle: activeCellStyle,
        },
        {
            key: 'scope',
            title: '范围',
            renderCell: (row: VisualTableColumns) => (
                <Group>
                    <Chip
                        size="xs"
                        checked={row.scope === TableScope.STRUCTURE || row.scope === TableScope.ALL}
                    >
                        结构
                    </Chip>
                    <Chip
                        size="xs"
                        checked={row.scope === TableScope.DATA || row.scope === TableScope.ALL}
                    >
                        数据
                    </Chip>
                </Group>
            ),
            maxWidth: 180,
            cellStyle: activeCellStyle,
        },
        {
            key: 'rules',
            title: '规则',
            renderCell: (row: VisualTableColumns) => '1212',
            cellStyle: activeCellStyle,
        },
    ]

    return (
        <>
            <Card withBorder p="md" mb="md" shadow="xs">
                <Stack gap="md">
                    <Group grow>
                        <Center>
                            <Text>同步方式</Text>
                        </Center>
                        <Paper shadow="xs">
                            <Button
                                variant="light"
                                color="green"
                                leftSection={<Ri24HoursLine />}
                                justify="space-between"
                            >
                                增量同步
                            </Button>
                        </Paper>
                        <Select
                            label="表数据同步"
                            description="数据同步方式"
                            data={[
                                { value: 'full', label: '全量覆盖' },
                                { value: 'diff', label: '差异覆盖' },
                            ]}
                            defaultValue="diff"
                        />
                        <Select
                            label="SQL 输出样式"
                            description="SQL 关键字大小写"
                            data={[
                                { value: 'origin', label: '原始' },
                                { value: 'upper', label: '大写' },
                                { value: 'lower', label: '小写' },
                            ]}
                            defaultValue="upper"
                        />
                        <Select
                            label="更新语句模式"
                            description="更新语句中包含的列"
                            data={[
                                { value: 'diff', label: '仅差异列' },
                                { value: 'all', label: '所有列' },
                            ]}
                            defaultValue="diff"
                        />
                    </Group>
                    <Group grow>
                        <Checkbox
                            label="包含 Schema"
                            description="生成的 SQL 是否包含 schema"
                            defaultChecked
                        />
                        <Checkbox
                            label="拆分 SQL 文件"
                            description="是否拆分 data 和 structure 生成的 SQL"
                            defaultChecked
                        />
                        <Checkbox
                            label="使用显式转换"
                            description="是否使用显式转换"
                            defaultChecked
                        />
                    </Group>
                </Stack>
            </Card>
            <ScrollArea h="100%" offsetScrollbars>
                <ListViewTable
                    striped
                    withTableBorder
                    highlightOnHover
                    enableColumnReordering={false}
                    columns={columns}
                    data={data}
                    rowKey="tableName"
                    stickyHeader
                    onRowClick={(row) => console.log('Clicked:', row.tableName)}
                />
            </ScrollArea>
        </>
    )
}
