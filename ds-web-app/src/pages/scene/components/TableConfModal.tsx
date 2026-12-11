import {interceptorApis} from '@/api/interceptor'
import {
    ActionIcon,
    Badge,
    Box,
    Button,
    Group,
    Menu,
    Paper,
    ScrollArea,
    SegmentedControl,
    Stack,
    TagsInput,
    Text,
    TextInput,
} from '@mantine/core'
import {useRequest} from 'ahooks'
import {useState} from 'react'
import {RiAddLine, RiDeleteBinLine, RiPlugLine, RiRulerLine,} from '@remixicon/react'

export interface TableConfModalProps {
    tableName: string
    initialConf: object
    onSave: (conf: object) => void
    doClose: () => void
}

type RuleType = 'keys' | 'ignore' | 'group' | 'gen' | 'pass' | 'filter' | 'ref' | 'update'

interface RuleItem {
    id: string
    type: RuleType
    columns: string[]
    mode: 'FULL' | 'DIFF' | 'update' | 'insert' | 'update-full'
    expr: string
}

interface AttrItem {
    key: string
    value: string
}

interface InterceptorItem {
    id: string
    name: string
    attrs: AttrItem[]
}

/** 规则与拦截器混排的卡片条目 */
type ConfItem = ({ kind: 'rule' } & RuleItem) | ({ kind: 'interceptor' } & InterceptorItem)

const RULE_TYPE_OPTIONS: Array<{ value: RuleType; label: string }> = [
    { value: 'keys', label: '主键 keys' },
    { value: 'ignore', label: '忽略 ignore' },
    { value: 'group', label: '分组 group' },
    { value: 'gen', label: '生成模式 gen' },
    { value: 'pass', label: '跳过 pass' },
    { value: 'filter', label: 'SQL过滤 filter' },
    { value: 'ref', label: '关联 ref' },
    { value: 'update', label: '更新 update' },
]

function ruleTypeLabel(type: RuleType): string {
    return RULE_TYPE_OPTIONS.find((option) => option.value === type)?.label ?? type
}

/** 表达式类规则（pass / filter / ref）的参数输入提示 */
function ruleExprPlaceholder(type: RuleType): string {
    if (type === 'pass') return 'SpEL 表达式，例如 status=1'
    if (type === 'filter') return 'SQL 条件，例如 status = 1 and deleted = 0'
    return '关联表达式，例如 $.parent_id -> $.id'
}

/** 规则卡片类型徽章列与拦截器参数名列的统一宽度，保证两侧编辑区宽度一致 */
const PARAM_COL_W = 180

function genId(): string {
    return Math.random().toString(36).slice(2, 10)
}

function normalizeRuleType(key: string): RuleType | null {
    const lower = key.toLowerCase()
    if (lower === 'keys' || lower === 'primarykeys') return 'keys'
    if (lower === 'ignore') return 'ignore'
    if (lower === 'group' || lower === 'groupby') return 'group'
    if (lower === 'gen' || lower === 'generate') return 'gen'
    if (lower === 'pass') return 'pass'
    if (lower === 'filter' || lower === 'where') return 'filter'
    if (lower === 'ref' || lower === 'relation') return 'ref'
    if (lower === 'update' || lower === 'update-statement') return 'update'
    return null
}

function parseRules(rules: unknown): RuleItem[] {
    const result: RuleItem[] = []
    if (!Array.isArray(rules)) return result
    for (const rule of rules) {
        if (!rule || typeof rule !== 'object') continue
        for (const [key, value] of Object.entries(rule)) {
            const type = normalizeRuleType(key)
            if (!type) continue
            const item: RuleItem = { id: genId(), type, columns: [], mode: 'FULL', expr: '' }
            const str = String(value ?? '')
            if (type === 'keys' || type === 'ignore' || type === 'group') {
                item.columns = str
                    .split(',')
                    .map((s) => s.trim())
                    .filter(Boolean)
            } else if (type === 'gen') {
                const mode = str.replace(/[<>]/g, '').toUpperCase()
                item.mode = mode === 'DIFF' ? 'DIFF' : 'FULL'
            } else if (type === 'update') {
                const mode = str.replace(/[<>]/g, '').trim().toLowerCase()
                item.mode =
                    mode === 'insert' || mode === 'update-full' || mode === 'update'
                        ? mode
                        : 'update'
            } else {
                item.expr = str
            }
            result.push(item)
        }
    }
    return result
}

function serializeRule(item: RuleItem): Record<string, string> {
    switch (item.type) {
        case 'keys':
            return { keys: item.columns.join(',') }
        case 'ignore':
            return { ignore: item.columns.join(',') }
        case 'group':
            return { group: item.columns.join(',') }
        case 'gen':
            return { gen: `<${item.mode}>` }
        case 'pass':
            return { pass: item.expr }
        case 'filter':
            return { filter: item.expr }
        case 'ref':
            return { ref: item.expr }
        case 'update':
            return { update: item.mode }
    }
}

function parseInterceptors(list: unknown): InterceptorItem[] {
    const result: InterceptorItem[] = []
    if (!Array.isArray(list)) return result
    for (const item of list) {
        if (typeof item === 'string') {
            result.push({ id: genId(), name: item, attrs: [] })
        } else if (item && typeof item === 'object') {
            for (const [name, attrs] of Object.entries(item)) {
                const attrList: AttrItem[] =
                    attrs && typeof attrs === 'object'
                        ? Object.entries(attrs).map(([key, value]) => ({
                              key,
                              value: String(value ?? ''),
                          }))
                        : []
                result.push({ id: genId(), name, attrs: attrList })
            }
        }
    }
    return result
}

function serializeInterceptor(item: InterceptorItem): unknown {
    const attrs: Record<string, string> = {}
    for (const attr of item.attrs) {
        const key = attr.key.trim()
        if (key) attrs[key] = attr.value
    }
    if (Object.keys(attrs).length === 0) return item.name
    return { [item.name]: attrs }
}

/** 将 attrs 对齐拦截器配置声明的统一参数：按参数名保留已有值，缺失参数补空值 */
function rebindAttrs(attrs: AttrItem[], params?: Record<string, string>): AttrItem[] {
    const keys = Object.keys(params || {})
    const valueByKey = new Map(attrs.map((item) => [item.key, item.value]))
    return keys.map((key) => ({ key, value: valueByKey.get(key) ?? '' }))
}

interface ParamEntry {
    key: string
    desc: string
    legacy: boolean
    value: string
}

export function TableConfModal({ tableName, initialConf, onSave, doClose }: TableConfModalProps) {
    const conf = (initialConf || {}) as Record<string, unknown>
    const [items, setItems] = useState<ConfItem[]>(() => [
        ...parseRules(conf.rules).map((rule) => ({ ...rule, kind: 'rule' as const })),
        ...parseInterceptors(conf.interceptor).map((interceptor) => ({
            ...interceptor,
            kind: 'interceptor' as const,
        })),
    ])

    const { data: interceptorConfigList } = useRequest(async () => {
        return await interceptorApis.getOptions()
    })

    const interceptorConfigOf = (name: string) =>
        interceptorConfigList?.find((item) => item.name === name)

    const updateRule = (id: string, patch: Partial<RuleItem>) => {
        setItems((prev) =>
            prev.map((item) =>
                item.kind === 'rule' && item.id === id ? { ...item, ...patch } : item,
            ),
        )
    }

    const updateInterceptor = (id: string, patch: Partial<InterceptorItem>) => {
        setItems((prev) =>
            prev.map((item) =>
                item.kind === 'interceptor' && item.id === id ? { ...item, ...patch } : item,
            ),
        )
    }

    const removeItem = (id: string) => {
        setItems((prev) => prev.filter((item) => item.id !== id))
    }

    const addRule = (type: RuleType) => {
        setItems((prev) => [
            ...prev,
            {
                id: genId(),
                kind: 'rule',
                type,
                columns: [],
                mode: type === 'update' ? 'update' : 'FULL',
                expr: '',
            },
        ])
    }

    const addInterceptor = (name: string) => {
        const config = interceptorConfigOf(name)
        setItems((prev) => [
            ...prev,
            {
                id: genId(),
                kind: 'interceptor',
                name,
                attrs: rebindAttrs([], config?.params),
            },
        ])
    }

    const updateParamValue = (item: InterceptorItem, key: string, value: string) => {
        updateInterceptor(item.id, {
            attrs: item.attrs.map((attr) => (attr.key === key ? { ...attr, value } : attr)),
        })
    }

    const handleSave = () => {
        const otherConf: Record<string, unknown> = {}
        for (const [key, value] of Object.entries(conf)) {
            if (key !== 'rules' && key !== 'interceptor') {
                otherConf[key] = value
            }
        }

        const serializedRules: Record<string, string>[] = []
        const serializedInterceptors: unknown[] = []
        for (const item of items) {
            if (item.kind === 'rule') {
                const rule = serializeRule(item)
                if (Object.values(rule).some((value) => value.trim() !== '')) {
                    serializedRules.push(rule)
                }
            } else if (item.name.trim() !== '') {
                serializedInterceptors.push(serializeInterceptor(item))
            }
        }

        const result: Record<string, unknown> = { ...otherConf }
        if (serializedRules.length > 0) result.rules = serializedRules
        if (serializedInterceptors.length > 0) result.interceptor = serializedInterceptors

        onSave(result)
        doClose()
    }

    /* ── 拦截器卡片：直接复用统一参数卡片，标题为拦截器名称 ─────── */
    const renderInterceptorCard = (item: InterceptorItem) => {
        const config = interceptorConfigOf(item.name)
        const configParams = config?.params || {}
        const paramEntries: ParamEntry[] = []
        for (const [key, desc] of Object.entries(configParams)) {
            const attr = item.attrs.find((a) => a.key === key)
            paramEntries.push({ key, desc: desc || '', legacy: false, value: attr?.value ?? '' })
        }
        for (const attr of item.attrs) {
            if (!(attr.key in configParams)) {
                paramEntries.push({
                    key: attr.key,
                    desc: '未在当前拦截器配置中声明',
                    legacy: true,
                    value: attr.value,
                })
            }
        }
        return (
            <Paper
                key={item.id}
                shadow="xs"
                withBorder
                p="xs"
                style={{ backgroundColor: 'var(--mantine-color-gray-light)' }}
            >
                <Stack gap="xs">
                    <Group justify="space-between" align="center" wrap="nowrap">
                        <Group gap={6} align="center" wrap="nowrap" style={{ minWidth: 0 }}>
                            <RiPlugLine size={15} color="var(--mantine-color-text)" />
                            <Text size="sm" fw={600} lineClamp={1}>
                                {item.name}
                            </Text>
                            {config?.description ? (
                                <Text size="xs" c="dimmed" lineClamp={1}>
                                    {config.description}
                                </Text>
                            ) : null}
                        </Group>
                        <ActionIcon
                            color="red"
                            variant="subtle"
                            aria-label="移除该拦截器"
                            style={{ flexShrink: 0 }}
                            onClick={() => removeItem(item.id)}
                        >
                            <RiDeleteBinLine size={16} color="var(--ai-color)" />
                        </ActionIcon>
                    </Group>

                    {/* 参数仅来自拦截器配置声明的统一参数，卡片内只填值 */}
                    {!config ? (
                        <Text size="xs" c="dimmed">
                            未找到该拦截器配置，请在「拦截器配置」页面确认其名称
                        </Text>
                    ) : paramEntries.length === 0 ? null : (
                        <Stack gap={6}>
                            {paramEntries.map((entry) => (
                                <Group key={entry.key} gap="xs" align="flex-start" wrap="nowrap">
                                    <Stack gap={2} w={PARAM_COL_W} style={{ flexShrink: 0 }}>
                                        <Group gap={6} wrap="nowrap">
                                            <Text size="sm">{entry.key}</Text>
                                            {entry.legacy && (
                                                <Badge size="xs" color="orange" variant="light">
                                                    旧参数
                                                </Badge>
                                            )}
                                        </Group>
                                        {entry.desc && (
                                            <Text size="xs" c="dimmed" lineClamp={2}>
                                                {entry.desc}
                                            </Text>
                                        )}
                                    </Stack>
                                    <TextInput
                                        className="flex-1"
                                        placeholder="参数值"
                                        value={entry.value}
                                        onChange={(event) =>
                                            updateParamValue(
                                                item,
                                                entry.key,
                                                event.currentTarget.value,
                                            )
                                        }
                                    />
                                    {entry.legacy && (
                                        <ActionIcon
                                            color="red"
                                            variant="subtle"
                                            aria-label="删除该旧参数"
                                            mt={2}
                                            onClick={() =>
                                                updateInterceptor(item.id, {
                                                    attrs: item.attrs.filter(
                                                        (attr) => attr.key !== entry.key,
                                                    ),
                                                })
                                            }
                                        >
                                            <RiDeleteBinLine size={14} color="var(--ai-color)" />
                                        </ActionIcon>
                                    )}
                                </Group>
                            ))}
                        </Stack>
                    )}
                </Stack>
            </Paper>
        )
    }

    /* ── 规则卡片：单行（类型徽章 + 编辑控件 + 删除） ───────────── */
    const renderRuleCard = (item: RuleItem) => {
        return (
            <Paper
                key={item.id}
                shadow="xs"
                withBorder
                p="xs"
                style={{ backgroundColor: 'var(--mantine-color-gray-light)' }}
            >
                <Group gap="xs" align="center" wrap="nowrap">
                    <Box w={PARAM_COL_W} style={{ flexShrink: 0 }}>
                        <Group gap={6} align="center" wrap="nowrap" style={{ minWidth: 0 }}>
                            <RiRulerLine size={15} color="var(--mantine-color-text)" />
                            <Text size="sm" fw={600} lineClamp={1}>
                                {ruleTypeLabel(item.type)}
                            </Text>
                        </Group>
                        {/*<Badge
                            variant="light"
                            radius="sm"
                            size="sm"
                            leftSection={
                                <RiRulerLine size={15} color="var(--mantine-color-dimmed)" />
                            }
                        >
                            {ruleTypeLabel(item.type)}
                        </Badge>*/}
                    </Box>
                    <Group gap="xs" wrap="nowrap" className="flex-1">
                        {(item.type === 'keys' ||
                            item.type === 'ignore' ||
                            item.type === 'group') && (
                            <TagsInput
                                className="flex-1"
                                value={item.columns}
                                onChange={(value) => updateRule(item.id, { columns: value })}
                                placeholder="输入列名后回车，支持 <ALL>"
                            />
                        )}
                        {item.type === 'gen' && (
                            <SegmentedControl
                                className="flex-1"
                                fullWidth
                                data={[
                                    { value: 'FULL', label: '全量' },
                                    { value: 'DIFF', label: '增量' },
                                ]}
                                value={item.mode}
                                onChange={(value) =>
                                    updateRule(item.id, {
                                        mode: value === 'DIFF' ? 'DIFF' : 'FULL',
                                    })
                                }
                            />
                        )}
                        {item.type === 'update' && (
                            <SegmentedControl
                                className="flex-1"
                                fullWidth
                                data={[
                                    { value: 'update', label: '更新差异字段' },
                                    { value: 'update-full', label: '更新全部字段' },
                                    { value: 'insert', label: '转为 delete+insert' },
                                ]}
                                value={item.mode}
                                onChange={(value) =>
                                    updateRule(item.id, {
                                        mode: (value as RuleItem['mode']) || 'update',
                                    })
                                }
                            />
                        )}
                        {(item.type === 'pass' || item.type === 'filter' || item.type === 'ref') && (
                            <TextInput
                                className="flex-1"
                                value={item.expr}
                                onChange={(event) =>
                                    updateRule(item.id, { expr: event.currentTarget.value })
                                }
                                placeholder={ruleExprPlaceholder(item.type)}
                            />
                        )}
                        <ActionIcon
                            color="red"
                            variant="subtle"
                            aria-label="删除该规则"
                            style={{ flexShrink: 0 }}
                            onClick={() => removeItem(item.id)}
                        >
                            <RiDeleteBinLine size={16} color="var(--ai-color)" />
                        </ActionIcon>
                    </Group>
                </Group>
            </Paper>
        )
    }

    const usedRuleTypes = new Set(
        items.filter((item) => item.kind === 'rule').map((item) => item.type),
    )
    const usedInterceptorNames = new Set(
        items.filter((item) => item.kind === 'interceptor').map((item) => item.name),
    )
    const availableRuleOptions = RULE_TYPE_OPTIONS.filter(
        (option) => !usedRuleTypes.has(option.value),
    )
    const availableInterceptorConfigs = (interceptorConfigList || []).filter(
        (config) => !usedInterceptorNames.has(config.name),
    )

    return (
        <Stack gap="sm">
            {/* 单个新增按钮：下拉选择规则类型或拦截器配置 */}
            <Group justify="flex-end" wrap="nowrap">
                <Menu
                    shadow="md"
                    width={240}
                    position="bottom-end"
                    styles={{
                        dropdown: {
                            maxHeight: 320,
                            overflowY: 'auto',
                            overscrollBehavior: 'contain',
                        },
                    }}
                >
                    <Menu.Target>
                        <Button
                            size="xs"
                            variant="light"
                            leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                        >
                            新增
                        </Button>
                    </Menu.Target>
                    <Menu.Dropdown>
                        <Menu.Label>规则类型</Menu.Label>
                        {availableRuleOptions.length === 0 ? (
                            <Menu.Item disabled>规则类型已全部添加</Menu.Item>
                        ) : (
                            availableRuleOptions.map((option) => (
                                <Menu.Item
                                    key={option.value}
                                    onClick={() => addRule(option.value)}
                                    leftSection={
                                        <RiRulerLine size={15} color="var(--mantine-color-text)" />
                                    }
                                >
                                    {option.label}
                                </Menu.Item>
                            ))
                        )}
                        <Menu.Divider />
                        <Menu.Label>拦截器配置</Menu.Label>
                        {!interceptorConfigList ? (
                            <Menu.Item disabled>加载中…</Menu.Item>
                        ) : interceptorConfigList.length === 0 ? (
                            <Menu.Item disabled>暂无拦截器配置</Menu.Item>
                        ) : availableInterceptorConfigs.length === 0 ? (
                            <Menu.Item disabled>拦截器配置已全部添加</Menu.Item>
                        ) : (
                            availableInterceptorConfigs.map((config) => (
                                <Menu.Item
                                    key={config.name}
                                    onClick={() => addInterceptor(config.name)}
                                    leftSection={
                                        <RiPlugLine size={15} color="var(--mantine-color-text)" />
                                    }
                                >
                                    {config.name}
                                </Menu.Item>
                            ))
                        )}
                    </Menu.Dropdown>
                </Menu>
            </Group>

            {/* 规则与拦截器混排的卡片列表 */}
            {items.length === 0 ? (
                <Text size="xs" c="dimmed" ta="center" py="md">
                    未配置规则或拦截器
                </Text>
            ) : (
                <ScrollArea.Autosize
                    mah="min(60vh, 440px)"
                    type="auto"
                    offsetScrollbars
                    scrollbarSize={6}
                    overscrollBehavior="contain"
                >
                    <Stack gap="xs" pr="xs">
                        {items.map((item) =>
                            item.kind === 'rule'
                                ? renderRuleCard(item)
                                : renderInterceptorCard(item),
                        )}
                    </Stack>
                </ScrollArea.Autosize>
            )}

            <Group justify="flex-end" gap="sm">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button onClick={handleSave}>保存</Button>
            </Group>
        </Stack>
    )
}
