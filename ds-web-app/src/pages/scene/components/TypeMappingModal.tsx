import { sceneApis } from '@/api/scene'
import { $devDatabase, $testDatabase } from '@/store/scene'
import type {
    TypeMappingConfig,
    TypeMappingDialect,
} from '@/utils/scene/configuration-def'
import {
    ActionIcon,
    Badge,
    Button,
    Group,
    Loader,
    ScrollArea,
    Select,
    Stack,
    Text,
    TextInput,
    Tooltip,
} from '@mantine/core'
import { RiAddLine, RiDeleteBinLine, RiRefreshLine } from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useAtomValue } from 'jotai'
import { useEffect, useState } from 'react'

const DIALECT_OPTIONS: Array<{ value: TypeMappingDialect; label: string }> = [
    { value: 'mysql', label: 'MySQL' },
    { value: 'oracle', label: 'Oracle' },
    { value: 'postgresql', label: 'PostgreSQL' },
    { value: 'kingbase', label: 'Kingbase' },
    { value: 'oceanbase', label: 'OceanBase (MySQL)' },
    { value: 'oceanbase_oracle', label: 'OceanBase (Oracle)' },
    { value: 'sqlserver', label: 'SQL Server' },
]

const MAX_ENTRIES = 200
const MAX_TYPE_NAME_LENGTH = 100
const MAX_TEMPLATE_LENGTH = 200

interface CustomRow {
    id: string
    source: TypeMappingDialect
    target: TypeMappingDialect
    typeName: string
    template: string
}

type PairOverrides = Record<string, Record<string, Record<string, string>>>

export interface TypeMappingModalProps {
    initialValue?: TypeMappingConfig
    onSave: (value: TypeMappingConfig | undefined) => void
    doClose: () => void
}

function genId(): string {
    return Math.random().toString(36).slice(2, 10)
}

function isDialect(value: string): value is TypeMappingDialect {
    return DIALECT_OPTIONS.some((option) => option.value === value)
}

/** 将场景中的 type-mapping 转为可编辑的嵌套结构（统一类型名为小写） */
function toOverrides(value?: TypeMappingConfig): PairOverrides {
    const result: PairOverrides = {}
    if (!value || typeof value !== 'object') return result
    for (const [source, targetMap] of Object.entries(value)) {
        if (!isDialect(source) || !targetMap || typeof targetMap !== 'object') continue
        for (const [target, typeMap] of Object.entries(targetMap)) {
            if (!isDialect(target) || !typeMap || typeof typeMap !== 'object') continue
            for (const [typeName, template] of Object.entries(typeMap)) {
                if (typeof template !== 'string') continue
                const normalizedTypeName = typeName.trim().toLowerCase()
                if (!normalizedTypeName) continue
                const sourceMap = (result[source] ??= {})
                const targetTypeMap = (sourceMap[target] ??= {})
                targetTypeMap[normalizedTypeName] = template
            }
        }
    }
    return result
}

function cloneOverrides(value: PairOverrides): PairOverrides {
    const next: PairOverrides = {}
    for (const [source, targetMap] of Object.entries(value)) {
        next[source] = {}
        for (const [target, typeMap] of Object.entries(targetMap)) {
            next[source][target] = { ...typeMap }
        }
    }
    return next
}

function setOverride(
    prev: PairOverrides,
    source: string,
    target: string,
    typeName: string,
    template: string,
): PairOverrides {
    const next = cloneOverrides(prev)
    const sourceMap = (next[source] ??= {})
    const targetMap = (sourceMap[target] ??= {})
    targetMap[typeName] = template
    return next
}

function removeOverride(
    prev: PairOverrides,
    source: string,
    target: string,
    typeName: string,
): PairOverrides {
    const next = cloneOverrides(prev)
    const sourceMap = next[source]
    const targetMap = sourceMap?.[target]
    if (!targetMap) return next
    delete targetMap[typeName]
    if (Object.keys(targetMap).length === 0) delete sourceMap![target]
    if (Object.keys(sourceMap!).length === 0) delete next[source]
    return next
}

function countOverrides(value: PairOverrides): number {
    let count = 0
    for (const targetMap of Object.values(value)) {
        for (const typeMap of Object.values(targetMap)) {
            count += Object.keys(typeMap).length
        }
    }
    return count
}

export function TypeMappingModal({ initialValue, onSave, doClose }: TypeMappingModalProps) {
    const devDatabase = useAtomValue($devDatabase)
    const testDatabase = useAtomValue($testDatabase)
    const defaultSource: TypeMappingDialect = isDialect(devDatabase.dialect || '')
        ? (devDatabase.dialect as TypeMappingDialect)
        : 'mysql'
    const defaultTarget: TypeMappingDialect = isDialect(testDatabase.dialect || '')
        ? (testDatabase.dialect as TypeMappingDialect)
        : 'mysql'
    const { data: builtin, loading, error, refresh } = useRequest(() =>
        sceneApis.getBuiltinTypeMappings(),
    )
    const [source, setSource] = useState<TypeMappingDialect>(defaultSource)
    const [target, setTarget] = useState<TypeMappingDialect>(defaultTarget)
    const [overrides, setOverrides] = useState<PairOverrides>({})
    const [customRows, setCustomRows] = useState<CustomRow[]>([])
    const [initialized, setInitialized] = useState(false)
    const [errorMessage, setErrorMessage] = useState<string | null>(null)

    useEffect(() => {
        if (!builtin || initialized) return
        const incoming = toOverrides(initialValue)
        const nextOverrides: PairOverrides = {}
        const nextCustomRows: CustomRow[] = []
        for (const [sourceKey, targetMap] of Object.entries(incoming)) {
            for (const [targetKey, typeMap] of Object.entries(targetMap)) {
                for (const [typeName, template] of Object.entries(typeMap)) {
                    const builtinTemplate =
                        builtin[sourceKey as TypeMappingDialect]?.[
                            targetKey as TypeMappingDialect
                        ]?.[typeName]
                    if (builtinTemplate === undefined) {
                        nextCustomRows.push({
                            id: genId(),
                            source: sourceKey as TypeMappingDialect,
                            target: targetKey as TypeMappingDialect,
                            typeName,
                            template,
                        })
                    } else if (template.trim() !== builtinTemplate.trim()) {
                        const sourceMap = (nextOverrides[sourceKey] ??= {})
                        const targetTypeMap = (sourceMap[targetKey] ??= {})
                        targetTypeMap[typeName] = template
                    }
                }
            }
        }
        setOverrides(nextOverrides)
        setCustomRows(nextCustomRows)
        setInitialized(true)
    }, [builtin, initialized, initialValue])

    const pairBuiltin = builtin?.[source]?.[target] ?? {}
    const pairOverrides = overrides[source]?.[target] ?? {}
    const builtinEntries = Object.entries(pairBuiltin).sort(([a], [b]) => a.localeCompare(b))
    const pairCustomRows = customRows.filter(
        (row) => row.source === source && row.target === target,
    )
    const modifiedCount = builtinEntries.filter(([typeName, builtinTemplate]) => {
        const value = pairOverrides[typeName] ?? builtinTemplate
        return value.trim() !== builtinTemplate.trim()
    }).length

    function handleBuiltinTemplateChange(
        typeName: string,
        builtinTemplate: string,
        value: string,
    ) {
        setErrorMessage(null)
        setOverrides((prev) => {
            if (value.trim() === builtinTemplate.trim()) {
                return removeOverride(prev, source, target, typeName)
            }
            return setOverride(prev, source, target, typeName, value)
        })
    }

    function resetBuiltinTemplate(typeName: string) {
        setErrorMessage(null)
        setOverrides((prev) => removeOverride(prev, source, target, typeName))
    }

    function addCustomRow() {
        if (countOverrides(overrides) + customRows.length >= MAX_ENTRIES) return
        setErrorMessage(null)
        setCustomRows((prev) => [
            ...prev,
            {
                id: genId(),
                source,
                target,
                typeName: '',
                template: '',
            },
        ])
    }

    function updateCustomRow(id: string, patch: Partial<CustomRow>) {
        setErrorMessage(null)
        setCustomRows((prev) =>
            prev.map((row) => (row.id === id ? { ...row, ...patch } : row)),
        )
    }

    function removeCustomRow(id: string) {
        setErrorMessage(null)
        setCustomRows((prev) => prev.filter((row) => row.id !== id))
    }

    function handleSave() {
        if (!builtin) return
        const result: PairOverrides = {}
        for (const [sourceKey, targetMap] of Object.entries(overrides)) {
            for (const [targetKey, typeMap] of Object.entries(targetMap)) {
                for (const [typeName, template] of Object.entries(typeMap)) {
                    const builtinTemplate =
                        builtin[sourceKey as TypeMappingDialect]?.[
                            targetKey as TypeMappingDialect
                        ]?.[typeName]
                    if (builtinTemplate !== undefined && template.trim() === builtinTemplate.trim()) {
                        continue
                    }
                    const finalTemplate = template.trim()
                    if (!finalTemplate) {
                        setErrorMessage(`源类型 ${typeName} 的目标类型模板不能为空`)
                        return
                    }
                    if (finalTemplate.length > MAX_TEMPLATE_LENGTH) {
                        setErrorMessage(
                            `源类型 ${typeName} 的目标类型模板长度不能超过 ${MAX_TEMPLATE_LENGTH}`,
                        )
                        return
                    }
                    const sourceMap = (result[sourceKey] ??= {})
                    const targetTypeMap = (sourceMap[targetKey] ??= {})
                    targetTypeMap[typeName] = finalTemplate
                }
            }
        }

        const seen = new Set<string>()
        for (const [sourceKey, targetMap] of Object.entries(result)) {
            for (const [targetKey, typeMap] of Object.entries(targetMap)) {
                for (const typeName of Object.keys(typeMap)) {
                    seen.add(`${sourceKey}->${targetKey}.${typeName}`)
                }
            }
        }

        for (let index = 0; index < customRows.length; index++) {
            const row = customRows[index]
            const typeName = row.typeName.trim().toLowerCase()
            const template = row.template.trim()
            if (!typeName && !template) continue
            if (!typeName) {
                setErrorMessage(`自定义映射第 ${index + 1} 行请输入源类型名`)
                return
            }
            if (!template) {
                setErrorMessage(`自定义映射第 ${index + 1} 行请输入目标类型模板`)
                return
            }
            if (typeName.length > MAX_TYPE_NAME_LENGTH) {
                setErrorMessage(
                    `自定义映射第 ${index + 1} 行源类型名长度不能超过 ${MAX_TYPE_NAME_LENGTH}`,
                )
                return
            }
            if (template.length > MAX_TEMPLATE_LENGTH) {
                setErrorMessage(
                    `自定义映射第 ${index + 1} 行目标类型模板长度不能超过 ${MAX_TEMPLATE_LENGTH}`,
                )
                return
            }
            const key = `${row.source}->${row.target}.${typeName}`
            if (seen.has(key)) {
                setErrorMessage(`类型映射重复：${row.source}->${row.target}.${typeName}`)
                return
            }
            seen.add(key)
            const builtinTemplate = builtin[row.source]?.[row.target]?.[typeName]
            // 与内置模板相同则不写入 type-mapping
            if (builtinTemplate !== undefined && template === builtinTemplate.trim()) continue
            const sourceMap = (result[row.source] ??= {})
            const targetTypeMap = (sourceMap[row.target] ??= {})
            targetTypeMap[typeName] = template
        }

        let count = 0
        for (const targetMap of Object.values(result)) {
            for (const typeMap of Object.values(targetMap)) {
                count += Object.keys(typeMap).length
            }
        }
        if (count > MAX_ENTRIES) {
            setErrorMessage(`类型映射最多配置 ${MAX_ENTRIES} 条`)
            return
        }
        onSave(count > 0 ? (result as TypeMappingConfig) : undefined)
        doClose()
    }

    if (loading || (!builtin && !error) || (builtin && !initialized)) {
        return (
            <Stack align="center" gap="sm" py="xl">
                <Loader size="sm" />
                <Text size="xs" c="dimmed">
                    加载内置类型映射配置...
                </Text>
                <Button size="xs" variant="default" onClick={doClose}>
                    取消
                </Button>
            </Stack>
        )
    }

    if (error || !builtin) {
        return (
            <Stack gap="sm">
                <Text size="xs" c="red">
                    加载内置类型映射配置失败
                </Text>
                <Group justify="flex-end" gap="sm">
                    <Button size="xs" variant="default" onClick={doClose}>
                        取消
                    </Button>
                    <Button size="xs" onClick={() => refresh()}>
                        重试
                    </Button>
                </Group>
            </Stack>
        )
    }

    return (
        <Stack gap="sm">
            <Text size="xs" c="dimmed">
                以下列出当前方向的内置类型映射。修改模板后会标记为“已修改”，保存时 type-mapping
                只记录修改项；未修改项标记为“内置”，不会写入 type-mapping。
            </Text>
            <Group grow gap="sm">
                <Select
                    size="xs"
                    label="源方言"
                    data={DIALECT_OPTIONS}
                    value={source}
                    onChange={(value) => {
                        if (value) {
                            setSource(value as TypeMappingDialect)
                            setErrorMessage(null)
                        }
                    }}
                    allowDeselect={false}
                />
                <Select
                    size="xs"
                    label="目标方言"
                    data={DIALECT_OPTIONS}
                    value={target}
                    onChange={(value) => {
                        if (value) {
                            setTarget(value as TypeMappingDialect)
                            setErrorMessage(null)
                        }
                    }}
                    allowDeselect={false}
                />
            </Group>
            <Text size="xs" c="dimmed">
                当前方向内置 {builtinEntries.length} 项，已修改 {modifiedCount} 项，自定义{' '}
                {pairCustomRows.length} 项
            </Text>
            <Group gap="xs" px="xs" wrap="nowrap">
                <Text size="xs" c="dimmed" w={160} style={{ flexShrink: 0 }}>
                    源类型
                </Text>
                <Text size="xs" c="dimmed" style={{ flex: 1 }}>
                    目标类型模板
                </Text>
                <Text size="xs" c="dimmed" w={56} ta="center">
                    状态
                </Text>
                <div style={{ width: 28 }} />
            </Group>
            <ScrollArea.Autosize mah="min(50vh, 400px)" type="auto" offsetScrollbars>
                <Stack gap="xs" pr="xs">
                    {builtinEntries.map(([typeName, builtinTemplate]) => {
                        const overrideValue = pairOverrides[typeName]
                        const value = overrideValue ?? builtinTemplate
                        const modified = overrideValue !== undefined
                        return (
                            <Group key={typeName} gap="xs" align="center" wrap="nowrap">
                                <Text
                                    size="xs"
                                    ff="monospace"
                                    w={160}
                                    style={{ flexShrink: 0 }}
                                    truncate
                                >
                                    {typeName}
                                </Text>
                                <TextInput
                                    size="xs"
                                    value={value}
                                    aria-label={`${typeName} 目标类型模板`}
                                    onChange={(event) =>
                                        handleBuiltinTemplateChange(
                                            typeName,
                                            builtinTemplate,
                                            event.currentTarget.value,
                                        )
                                    }
                                    style={{ flex: 1 }}
                                />
                                <Badge
                                    size="xs"
                                    variant="light"
                                    color={modified ? 'orange' : 'gray'}
                                    fw={400}
                                    w={56}
                                    miw={56}
                                    styles={{ label: { fontWeight: 400 } }}
                                >
                                    {modified ? '已修改' : '内置'}
                                </Badge>
                                <Tooltip label="恢复内置模板">
                                    <ActionIcon
                                        size="sm"
                                        variant="subtle"
                                        aria-label={`恢复 ${typeName} 内置模板`}
                                        onClick={() => resetBuiltinTemplate(typeName)}
                                        disabled={!modified}
                                    >
                                        <RiRefreshLine size={14} />
                                    </ActionIcon>
                                </Tooltip>
                            </Group>
                        )
                    })}

                    {pairCustomRows.map((row, index) => (
                        <Group key={row.id} gap="xs" align="center" wrap="nowrap">
                            <TextInput
                                size="xs"
                                value={row.typeName}
                                placeholder="源类型名"
                                aria-label={`自定义映射第 ${index + 1} 行源类型`}
                                onChange={(event) =>
                                    updateCustomRow(row.id, {
                                        typeName: event.currentTarget.value,
                                    })
                                }
                                style={{ width: 160, flexShrink: 0 }}
                            />
                            <TextInput
                                size="xs"
                                value={row.template}
                                placeholder="如 datetime(${precision})"
                                aria-label={`自定义映射第 ${index + 1} 行目标类型模板`}
                                onChange={(event) =>
                                    updateCustomRow(row.id, {
                                        template: event.currentTarget.value,
                                    })
                                }
                                style={{ flex: 1 }}
                            />
                            <Badge
                                size="xs"
                                variant="light"
                                color="blue"
                                fw={400}
                                w={56}
                                miw={56}
                                styles={{ label: { fontWeight: 400 } }}
                            >
                                自定义
                            </Badge>
                            <ActionIcon
                                size="sm"
                                variant="subtle"
                                color="red"
                                aria-label={`删除自定义映射第 ${index + 1} 行`}
                                onClick={() => removeCustomRow(row.id)}
                            >
                                <RiDeleteBinLine size={14} />
                            </ActionIcon>
                        </Group>
                    ))}
                </Stack>
            </ScrollArea.Autosize>

            {errorMessage && (
                <Text size="xs" c="red">
                    {errorMessage}
                </Text>
            )}

            <Group justify="space-between">
                <Button
                    size="xs"
                    variant="light"
                    leftSection={<RiAddLine size={15} />}
                    onClick={addCustomRow}
                    disabled={countOverrides(overrides) + customRows.length >= MAX_ENTRIES}
                >
                    新增映射
                </Button>
                <Group gap="sm">
                    <Button size="xs" variant="default" onClick={doClose}>
                        取消
                    </Button>
                    <Button size="xs" onClick={handleSave}>
                        确定
                    </Button>
                </Group>
            </Group>
        </Stack>
    )
}
