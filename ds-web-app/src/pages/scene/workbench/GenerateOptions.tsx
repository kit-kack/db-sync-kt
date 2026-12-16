import type { Generate } from '@/utils/scene/configuration-def'
import {
    Card,
    Center,
    Divider,
    Group,
    MultiSelect,
    NumberInput,
    SegmentedControl,
    Select,
    Stack,
    Switch,
    TagsInput,
    Text,
    ThemeIcon,
} from '@mantine/core'
import { RiSendToBack, RiSwap2Fill } from '@remixicon/react'

/** 与后端 generate.structure-diff-items 一致的结构对比项 */
export const STRUCTURE_DIFF_ITEM_OPTIONS = [
    { value: 'basic', label: '基本表结构' },
    { value: 'index', label: '索引' },
    { value: 'foreignIndex', label: '外键' },
    { value: 'function', label: '函数' },
    { value: 'procedure', label: '存储过程' },
    { value: 'trigger', label: '触发器' },
    { value: 'view', label: '视图' },
    { value: 'sequence', label: '序列' },
]

/** 与后端 StructureDiffItem.DEFAULT 一致：未配置时只对比这三项 */
const DEFAULT_STRUCTURE_DIFF_ITEMS = ['basic', 'index', 'foreignIndex']

export function parseStructureDiffItems(value?: string): string[] {
    const items = (value ?? '')
        .split(',')
        .map((item) => item.trim())
        .filter(Boolean)
    return items.length === 0 ? DEFAULT_STRUCTURE_DIFF_ITEMS : items
}

// 与可视化编辑模式（VisualEditor）保持一致的数据同步方式选项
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

export function SyncStrategyCard({
    value,
    onChange,
}: {
    value: 'diff' | 'full'
    onChange: (value: 'diff' | 'full') => void
}) {
    return (
        <Card withBorder p="sm">
            <Stack gap={2}>
                <Text size="sm" fw={500}>
                    同步策略
                </Text>
                <Text size="xs" c="dimmed">
                    选择结构与数据的生成方式
                </Text>
            </Stack>
            <SegmentedControl
                fullWidth
                mt="sm"
                data={PRESET_SYNC_WAY_LIST}
                withItemsBorders={false}
                classNames={{
                    indicator:
                        value === 'full'
                            ? 'bg-[var(--mantine-color-orange-light)]!'
                            : 'bg-[var(--mantine-color-green-light)]!',
                }}
                value={value}
                onChange={(next) => onChange(next === 'full' ? 'full' : 'diff')}
            />
        </Card>
    )
}

export interface GenerateOptionsCardProps {
    generate?: Generate
    onChange: <K extends keyof Generate>(key: K, value: Generate[K]) => void
}

export function GenerateOptionsCard({ generate, onChange }: GenerateOptionsCardProps) {
    const supportBatchInsert = generate?.['support-batch-insert'] || false
    return (
        <Card withBorder p="sm">
            <Text size="sm" fw={500}>
                生成选项
            </Text>
            <Stack gap="xs" mt="sm">
                <Select
                    size="xs"
                    label="SQL 输出样式"
                    data={[
                        { value: 'uppercase', label: '大写' },
                        { value: 'lowercase', label: '小写' },
                    ]}
                    value={generate?.['sql-output-style'] || 'uppercase'}
                    onChange={(value) =>
                        onChange('sql-output-style', (value || 'uppercase') as Generate['sql-output-style'])
                    }
                    allowDeselect={false}
                />
                <Select
                    size="xs"
                    label="更新语句模式"
                    data={[
                        { value: 'update', label: '更新差异字段' },
                        { value: 'update-full', label: '更新全部字段' },
                        { value: 'insert', label: '转换为 delete+insert' },
                    ]}
                    value={generate?.['update-statement'] || 'update'}
                    onChange={(value) =>
                        onChange('update-statement', (value || 'update') as Generate['update-statement'])
                    }
                    allowDeselect={false}
                />
                <MultiSelect
                    size="xs"
                    label="结构对比项"
                    data={STRUCTURE_DIFF_ITEM_OPTIONS}
                    value={parseStructureDiffItems(generate?.['structure-diff-items'])}
                    onChange={(value) => {
                        // 后端把空值视为全部对比，这里至少保留一项，避免界面与实际行为不一致
                        if (value.length === 0) return
                        onChange('structure-diff-items', value.join(','))
                    }}
                />
                <TagsInput
                    size="xs"
                    label="差异忽略列"
                    placeholder="输入列名后回车"
                    value={generate?.['diff-ignore-columns'] || []}
                    onChange={(value) =>
                        onChange(
                            'diff-ignore-columns',
                            value.map((item) => item.toLowerCase()),
                        )
                    }
                />
                <Divider my={4} />
                <Switch
                    size="xs"
                    label="包含 schema"
                    checked={generate?.['include-schema'] || false}
                    onChange={(event) => onChange('include-schema', event.currentTarget.checked)}
                />
                <Switch
                    size="xs"
                    label="SQL 文件拆分"
                    checked={generate?.['sql-file-split'] || false}
                    onChange={(event) => onChange('sql-file-split', event.currentTarget.checked)}
                />
                <Switch
                    size="xs"
                    label="结构自动检测"
                    description="开启后，所有未忽略的表都会对比结构，无需逐表勾选"
                    checked={generate?.['structure-auto-check'] || false}
                    onChange={(event) =>
                        onChange('structure-auto-check', event.currentTarget.checked)
                    }
                />
                <Switch
                    size="xs"
                    label="字段名忽略大小写"
                    checked={generate?.['column-name-ignore-case'] !== false}
                    onChange={(event) =>
                        onChange('column-name-ignore-case', event.currentTarget.checked)
                    }
                />
                <Switch
                    size="xs"
                    label="生成对象删除语句"
                    description="为视图、函数、存储过程、触发器、序列生成整对象 DROP"
                    checked={generate?.['structure-diff-drop'] || false}
                    onChange={(event) => onChange('structure-diff-drop', event.currentTarget.checked)}
                />
                <Switch
                    size="xs"
                    label="批量 INSERT"
                    checked={supportBatchInsert}
                    onChange={(event) =>
                        onChange('support-batch-insert', event.currentTarget.checked)
                    }
                />
                {supportBatchInsert && (
                    <Group gap="xs" pl={26} wrap="nowrap">
                        <Text size="xs" c="dimmed">
                            每批条数
                        </Text>
                        <NumberInput
                            size="xs"
                            w={90}
                            min={2}
                            hideControls
                            value={generate?.['batch-insert-size']}
                            onChange={(value) =>
                                onChange(
                                    'batch-insert-size',
                                    value === '' ? undefined : Number(value),
                                )
                            }
                        />
                    </Group>
                )}
            </Stack>
        </Card>
    )
}
