import {interceptorApis} from '@/api/interceptor'
import {ActionIcon, Button, Group, SegmentedControl, Select, Stack, Tabs, TagsInput, TextInput} from '@mantine/core'
import {useRequest} from 'ahooks'
import {useState} from 'react'
import {RiAddLine, RiDeleteBinLine,} from '@remixicon/react'

export interface TableConfModalProps {
    tableName: string
    initialConf: object
    onSave: (conf: object) => void
    doClose: () => void
}

type RuleType = 'keys' | 'ignore' | 'group' | 'gen' | 'pass' | 'ref' | 'update'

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

const RULE_TYPE_OPTIONS: Array<{ value: RuleType; label: string }> = [
    { value: 'keys', label: '主键 keys' },
    { value: 'ignore', label: '忽略 ignore' },
    { value: 'group', label: '分组 group' },
    { value: 'gen', label: '生成模式 gen' },
    { value: 'pass', label: '跳过 pass' },
    { value: 'ref', label: '关联 ref' },
    { value: 'update', label: '更新 update' },
]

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
                    mode === 'insert' || mode === 'update-full' || mode === 'update' ? mode : 'update'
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

export function TableConfModal({ tableName, initialConf, onSave, doClose }: TableConfModalProps) {
    const conf = (initialConf || {}) as Record<string, unknown>
    const [rules, setRules] = useState<RuleItem[]>(() => parseRules(conf.rules))
    const [interceptors, setInterceptors] = useState<InterceptorItem[]>(() =>
        parseInterceptors(conf.interceptor),
    )

    const { data: interceptorConfigList } = useRequest(async () => {
        return await interceptorApis.getOptions()
    })

    const interceptorNameOptions = Array.from(
        new Map(
            (interceptorConfigList || [])
                .map((item) => ({ value: item.name, label: item.name }))
                .concat(
                    interceptors
                        .filter(
                            (item) =>
                                item.name &&
                                !interceptorConfigList?.some((c) => c.name === item.name),
                        )
                        .map((item) => ({ value: item.name, label: item.name })),
                )
                .map((option) => [option.value, option]),
        ).values(),
    )

    const updateRule = (id: string, patch: Partial<RuleItem>) => {
        setRules((prev) => prev.map((rule) => (rule.id === id ? { ...rule, ...patch } : rule)))
    }

    const updateInterceptor = (id: string, patch: Partial<InterceptorItem>) => {
        setInterceptors((prev) =>
            prev.map((item) => (item.id === id ? { ...item, ...patch } : item)),
        )
    }

    const handleSave = () => {
        const otherConf: Record<string, unknown> = {}
        for (const [key, value] of Object.entries(conf)) {
            if (key !== 'rules' && key !== 'interceptor') {
                otherConf[key] = value
            }
        }

        const serializedRules = rules
            .map(serializeRule)
            .filter((rule) => Object.values(rule).some((value) => value.trim() !== ''))
        const serializedInterceptors = interceptors
            .filter((item) => item.name.trim() !== '')
            .map(serializeInterceptor)

        const result: Record<string, unknown> = { ...otherConf }
        if (serializedRules.length > 0) result.rules = serializedRules
        if (serializedInterceptors.length > 0) result.interceptor = serializedInterceptors

        onSave(result)
        doClose()
    }

    return (
        <Stack gap="md">
            <Tabs defaultValue="rules">
                <Tabs.List>
                    <Tabs.Tab value="rules">规则 rules</Tabs.Tab>
                    <Tabs.Tab value="interceptor">拦截器 interceptor</Tabs.Tab>
                </Tabs.List>

                <Tabs.Panel value="rules" pt="sm">
            <Stack gap="xs">
                {rules.map((rule) => (
                    <Group key={rule.id} gap="xs" align="center" wrap="nowrap">
                        <Select
                            data={RULE_TYPE_OPTIONS}
                            value={rule.type}
                            onChange={(value) => {
                                const nextType = (value as RuleType) || 'keys'
                                updateRule(rule.id, {
                                    type: nextType,
                                    mode: nextType === 'gen' ? 'FULL' : nextType === 'update' ? 'update' : 'FULL',
                                })
                            }}
                            w={150}
                        />
                        {(rule.type === 'keys' || rule.type === 'ignore' || rule.type === 'group') && (
                            <TagsInput
                                value={rule.columns}
                                onChange={(value) => updateRule(rule.id, { columns: value })}
                                placeholder="输入列名后回车，支持 <ALL>"
                                className="flex-1"
                            />
                        )}
                        {rule.type === 'gen' && (
                            <SegmentedControl
                                data={[
                                    { value: 'FULL', label: '全量' },
                                    { value: 'DIFF', label: '增量' },
                                ]}
                                value={rule.mode}
                                onChange={(value) =>
                                    updateRule(rule.id, { mode: value === 'DIFF' ? 'DIFF' : 'FULL' })
                                }
                            />
                        )}
                        {rule.type === 'update' && (
                            <SegmentedControl
                                data={[
                                    { value: 'update', label: '更新差异字段' },
                                    { value: 'update-full', label: '更新全部字段' },
                                    { value: 'insert', label: '转为 delete+insert' }
                                ]}
                                value={rule.mode}
                                onChange={(value) =>
                                    updateRule(rule.id, {
                                        mode: (value as RuleItem['mode']) || 'update',
                                    })
                                }
                            />
                        )}
                        {(rule.type === 'pass' || rule.type === 'ref') && (
                            <TextInput
                                value={rule.expr}
                                onChange={(event) =>
                                    updateRule(rule.id, { expr: event.currentTarget.value })
                                }
                                placeholder={
                                    rule.type === 'pass'
                                        ? 'SpEL 表达式，例如 status=1'
                                        : '关联表达式，例如 $.parent_id -> $.id'
                                }
                                className="flex-1"
                            />
                        )}
                        <ActionIcon
                            color="red"
                            variant="subtle"
                            onClick={() =>
                                setRules((prev) => prev.filter((item) => item.id !== rule.id))
                            }
                        >
                            <RiDeleteBinLine size={14} color="var(--ai-color)" />
                        </ActionIcon>
                    </Group>
                ))}
                <Button
                    variant="light"
                    size="xs"
                    leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                    onClick={() =>
                        setRules((prev) => [
                            ...prev,
                            { id: genId(), type: 'keys', columns: [], mode: 'FULL', expr: '' },
                        ])
                    }
                >
                    新增规则
                </Button>
            </Stack>

                </Tabs.Panel>

                <Tabs.Panel value="interceptor" pt="sm">
            <Stack gap="xs">
                {interceptors.map((item) => (
                    <Stack key={item.id} gap="xs">
                        <Group gap="xs" align="center" wrap="nowrap">
                            <Select
                                data={interceptorNameOptions}
                                value={item.name || null}
                                onChange={(value) => {
                                    const option = interceptorConfigList?.find(
                                        (c) => c.name === value,
                                    )
                                    const paramKeys = Object.keys(option?.params || {})
                                    updateInterceptor(item.id, {
                                        name: value || '',
                                        attrs:
                                            value && paramKeys.length > 0 && item.attrs.length === 0
                                                ? paramKeys.map((key) => ({ key, value: '' }))
                                                : item.attrs,
                                    })
                                }}
                                placeholder="选择拦截器"
                                searchable
                                className="flex-1"
                            />
                            <ActionIcon
                                color="red"
                                variant="subtle"
                                onClick={() =>
                                    setInterceptors((prev) =>
                                        prev.filter((interceptor) => interceptor.id !== item.id),
                                    )
                                }
                            >
                                <RiDeleteBinLine size={14} color="var(--ai-color)" />
                            </ActionIcon>
                        </Group>
                        {item.attrs.map((attr, attrIndex) => (
                            <Group key={attrIndex} gap="xs" align="center" wrap="nowrap">
                                <TextInput
                                    placeholder="参数名"
                                    value={attr.key}
                                    onChange={(event) =>
                                        updateInterceptor(item.id, {
                                            attrs: item.attrs.map((a, i) =>
                                                i === attrIndex
                                                    ? { ...a, key: event.currentTarget.value }
                                                    : a,
                                            ),
                                        })
                                    }
                                />
                                <TextInput
                                    placeholder="参数值"
                                    value={attr.value}
                                    className="flex-1"
                                    onChange={(event) =>
                                        updateInterceptor(item.id, {
                                            attrs: item.attrs.map((a, i) =>
                                                i === attrIndex
                                                    ? { ...a, value: event.currentTarget.value }
                                                    : a,
                                            ),
                                        })
                                    }
                                />
                                <ActionIcon
                                    color="red"
                                    variant="subtle"
                                    onClick={() =>
                                        updateInterceptor(item.id, {
                                            attrs: item.attrs.filter((_, i) => i !== attrIndex),
                                        })
                                    }
                                >
                                    <RiDeleteBinLine size={14} color="var(--ai-color)" />
                                </ActionIcon>
                            </Group>
                        ))}
                        <Button
                            variant="subtle"
                            size="xs"
                            leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                            onClick={() =>
                                updateInterceptor(item.id, {
                                    attrs: [...item.attrs, { key: '', value: '' }],
                                })
                            }
                        >
                            新增参数
                        </Button>
                    </Stack>
                ))}
                <Button
                    variant="light"
                    size="xs"
                    leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                    onClick={() =>
                        setInterceptors((prev) => [...prev, { id: genId(), name: '', attrs: [] }])
                    }
                >
                    新增拦截器
                </Button>
            </Stack>
                </Tabs.Panel>
            </Tabs>

            <Group justify="flex-end" gap="sm">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button onClick={handleSave}>保存</Button>
            </Group>
        </Stack>
    )
}
