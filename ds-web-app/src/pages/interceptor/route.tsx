import {interceptorApis, type InterceptorCode, type InterceptorConfig} from '@/api/interceptor'
import {aiApis} from '@/api/ai'
import {$theme} from '@/store/ui'
import {
    ActionIcon,
    Box,
    Button,
    Card,
    Collapse,
    Divider,
    Group,
    Loader,
    Menu,
    NavLink,
    ScrollArea,
    Stack,
    Tabs,
    Text,
    TextInput,
} from '@mantine/core'
import {modals} from '@mantine/modals'
import {notifications} from '@mantine/notifications'
import {Editor} from '@monaco-editor/react'
import {DragDropContext, Draggable, Droppable, type DropResult} from '@hello-pangea/dnd'
import {
    RiAddLine,
    RiArrowDownSLine,
    RiCloseLine,
    RiDeleteBinLine,
    RiDraggable,
    RiFileCodeLine,
    RiRefreshLine,
    RiSparklingLine,
} from '@remixicon/react'
import {useRequest} from 'ahooks'
import {useDisclosure} from '@mantine/hooks'
import {useAtomValue} from 'jotai'
import {useEffect, useState} from 'react'

const EMPTY_CODE: InterceptorCode = {
    'data-full': '',
    'data-diff': '',
    'structure-full': '',
    'structure-diff': '',
}

const CODE_FIELD_LIST: Array<{ key: keyof InterceptorCode; label: string; description: string }> = [
    { key: 'data-full', label: '数据-全量', description: 'DML · FULL' },
    { key: 'data-diff', label: '数据-差异', description: 'DML · DIFF' },
    { key: 'structure-full', label: '结构-全量', description: 'DDL · FULL' },
    { key: 'structure-diff', label: '结构-差异', description: 'DDL · DIFF' },
]

const EDITOR_OPTIONS = {
    minimap: { enabled: false },
    scrollBeyondLastLine: false,
    fontSize: 13,
    lineHeight: 20,
    automaticLayout: true,
    tabSize: 4,
    insertSpaces: true,
} as const

const AI_PANEL_WIDTH = 'clamp(340px, 30vw, 480px)'

interface ParamItem {
    key: string
    value: string
}

interface InterceptorFormState {
    name: string
    rawName?: string
    description: string
    sort: number
    code: InterceptorCode
    params: ParamItem[]
}

function toParamList(params?: Record<string, string>): ParamItem[] {
    return Object.entries(params || {}).map(([key, value]) => ({ key, value }))
}

function toParamsMap(paramList: ParamItem[]): Record<string, string> {
    const params: Record<string, string> = {}
    for (const item of paramList) {
        const key = item.key.trim()
        if (!key) {
            continue
        }
        params[key] = item.value
    }
    return params
}

function InterceptorCodeEditor({
    code,
    theme,
    onChange,
}: {
    code: InterceptorCode
    theme: string
    onChange: (code: InterceptorCode) => void
}) {
    return (
        <Tabs
            defaultValue="data-full"
            h="100%"
            style={{ display: 'flex', flexDirection: 'column' }}
        >
            <Tabs.List>
                {CODE_FIELD_LIST.map((field) => (
                    <Tabs.Tab key={field.key} value={field.key}>
                        {field.label}
                    </Tabs.Tab>
                ))}
            </Tabs.List>

            {CODE_FIELD_LIST.map((field) => (
                <Tabs.Panel
                    key={field.key}
                    value={field.key}
                    pt="sm"
                    style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}
                >
                    <Box style={{ flex: 1, minHeight: 0 }}>
                        <Editor
                            height="100%"
                            language="kotlin"
                            value={code[field.key] || ''}
                            theme={theme}
                            options={EDITOR_OPTIONS}
                            onChange={(value) =>
                                onChange({
                                    ...code,
                                    [field.key]: value || '',
                                })
                            }
                        />
                    </Box>
                </Tabs.Panel>
            ))}
        </Tabs>
    )
}

function InterceptorParamsEditor({
    paramList,
    onChange,
}: {
    paramList: ParamItem[]
    onChange: (paramList: ParamItem[]) => void
}) {
    return (
        <Stack gap="xs">
            {paramList.map((item, index) => (
                <Group key={index} gap="xs" align="start" wrap="nowrap">
                    <TextInput
                        placeholder="参数名，例如 param1"
                        value={item.key}
                        onChange={(event) =>
                            onChange(
                                paramList.map((param, paramIndex) =>
                                    paramIndex === index
                                        ? { ...param, key: event.currentTarget.value }
                                        : param,
                                ),
                            )
                        }
                    />
                    <TextInput
                        placeholder="参数描述，例如 版本字段名"
                        value={item.value}
                        className="flex-1"
                        onChange={(event) =>
                            onChange(
                                paramList.map((param, paramIndex) =>
                                    paramIndex === index
                                        ? { ...param, value: event.currentTarget.value }
                                        : param,
                                ),
                            )
                        }
                    />
                    <ActionIcon
                        color="red"
                        variant="subtle"
                        mt="xs"
                        onClick={() =>
                            onChange(paramList.filter((_, paramIndex) => paramIndex !== index))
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
                onClick={() => onChange([...paramList, { key: '', value: '' }])}
            >
                新增参数
            </Button>
        </Stack>
    )
}

export function InterceptorPage() {
    const theme = useAtomValue($theme)
    const {
        data: interceptorList,
        loading,
        refresh,
    } = useRequest(async () => {
        return await interceptorApis.getList()
    })

    const [orderedList, setOrderedList] = useState<InterceptorConfig[]>([])
    const [selectedName, setSelectedName] = useState<string | null>(null)
    const [creating, setCreating] = useState(false)
    const [saving, setSaving] = useState(false)
    const [deleting, setDeleting] = useState(false)
    const [form, setForm] = useState<InterceptorFormState>({
        name: '',
        description: '',
        sort: 0,
        code: { ...EMPTY_CODE },
        params: [],
    })
    const [paramsOpened, { toggle: toggleParams }] = useDisclosure(false)
    const [aiIntroOpened, {open: openAiIntro, close: closeAiIntro}] = useDisclosure(false)
    const [aiPanelWidth, setAiPanelWidth] = useState(0)
    const [aiIntroLoading, setAiIntroLoading] = useState(false)
    const [aiIntro, setAiIntro] = useState('')
    const [aiIntroError, setAiIntroError] = useState<string | null>(null)

    useEffect(() => {
        if (!aiIntroOpened) {
            setAiPanelWidth(0)
            return
        }
        const updateWidth = () => {
            const width = Math.min(480, Math.max(340, window.innerWidth * 0.3))
            setAiPanelWidth(Math.round(width))
        }
        updateWidth()
        window.addEventListener('resize', updateWidth)
        return () => window.removeEventListener('resize', updateWidth)
    }, [aiIntroOpened])

    useEffect(() => {
        setOrderedList(interceptorList || [])
    }, [interceptorList])

    const selectedInterceptor = orderedList.find((item) => item.name === selectedName) || null
    const showEditor = creating || !!selectedInterceptor

    useEffect(() => {
        if (creating) {
            setForm({
                name: '',
                description: '',
                sort: (orderedList.length || 0),
                code: { ...EMPTY_CODE },
                params: [],
            })
            return
        }
        if (selectedInterceptor) {
            setForm({
                name: selectedInterceptor.name,
                rawName: selectedInterceptor.name,
                description: selectedInterceptor.description || '',
                sort: selectedInterceptor.sort ?? 0,
                code: { ...EMPTY_CODE, ...(selectedInterceptor.code || {}) },
                params: toParamList(selectedInterceptor.params),
            })
        }
    }, [creating, selectedName, orderedList])

    const handleDragEnd = (result: DropResult) => {
        if (!result.destination || result.destination.index === result.source.index) {
            return
        }
        const nextList = [...orderedList]
        const [moved] = nextList.splice(result.source.index, 1)
        nextList.splice(result.destination.index, 0, moved)
        setOrderedList(nextList)
        interceptorApis
            .updateSort(nextList.map((item) => item.name))
            .then(() => {
                refresh()
            })
            .catch(() => {
                refresh()
            })
    }

    const handleSave = async () => {
        try {
            const name = form.name.trim()
            if (!name) {
                notifications.show({
                    title: '保存失败',
                    message: '拦截器名称不能为空',
                    color: 'red',
                })
                return
            }

            const params = toParamsMap(form.params)
            const keySet = new Set<string>()
            for (const item of form.params) {
                const key = item.key.trim()
                if (!key) {
                    continue
                }
                if (keySet.has(key)) {
                    notifications.show({
                        title: '保存失败',
                        message: `参数名 ${key} 重复`,
                        color: 'red',
                    })
                    return
                }
                keySet.add(key)
            }

            setSaving(true)
            await interceptorApis.save({
                name,
                rawName: form.rawName,
                description: form.description.trim() || undefined,
                sort: form.sort,
                code: form.code,
                params,
            })
            notifications.show({
                title: '保存成功',
                message: '拦截器配置已保存',
            })
            const savedConfig: InterceptorConfig = {
                name,
                description: form.description.trim() || undefined,
                sort: form.sort,
                code: form.code,
                params,
            }
            setOrderedList((prev) => {
                if (creating) {
                    return [...prev, savedConfig]
                }
                return prev.map((item) => (item.name === form.rawName ? savedConfig : item))
            })
            setCreating(false)
            setSelectedName(name)
            refresh()
        } catch (error) {
            notifications.show({
                title: '保存失败',
                message: error instanceof Error ? error.message : '保存失败',
                color: 'red',
            })
        } finally {
            setSaving(false)
        }
    }

    const handleDelete = () => {
        const target = selectedInterceptor
        if (!target) {
            return
        }
        modals.openConfirmModal({
            title: '删除拦截器',
            children: (
                <Text size="sm">
                    确定要删除拦截器 <strong>{target.name}</strong> 吗？此操作不可撤销。
                </Text>
            ),
            labels: { confirm: '删除', cancel: '取消' },
            confirmProps: { color: 'red' },
            onConfirm: async () => {
                try {
                    setDeleting(true)
                    await interceptorApis.remove(target.name)
                    notifications.show({
                        title: '删除成功',
                        message: '拦截器配置已删除',
                    })
                    if (selectedName === target.name) {
                        setSelectedName(null)
                    }
                    refresh()
                } catch (error) {
                    notifications.show({
                        title: '删除失败',
                        message: error instanceof Error ? error.message : '删除失败',
                        color: 'red',
                    })
                } finally {
                    setDeleting(false)
                }
            },
        })
    }

    const editorTheme = theme === 'dark' ? 'vs-dark' : 'light'

    async function requestAiIntro(regenerate = false) {
        const code = Object.fromEntries(
            Object.entries(form.code).filter(([, value]) => value?.trim()),
        ) as InterceptorCode
        if (Object.keys(code).length === 0) {
            notifications.show({
                message: '请先填写拦截脚本',
                color: 'yellow',
            })
            return
        }
        setAiIntroLoading(true)
        setAiIntroError(null)
        if (!regenerate) {
            setAiIntro('')
        }
        try {
            const result = await aiApis.analyzeInterceptorIntro(
                {
                    name: form.name.trim() || undefined,
                    description: form.description.trim() || undefined,
                    params: toParamsMap(form.params),
                    code,
                },
                regenerate,
            )
            setAiIntro(result.intro)
        } catch (error) {
            setAiIntroError(error instanceof Error ? error.message : 'AI 分析失败，请稍后重试')
        } finally {
            setAiIntroLoading(false)
        }
    }

    function handleOpenAiIntro() {
        setAiIntro('')
        setAiIntroError(null)
        openAiIntro()
        void requestAiIntro(false)
    }

    return (
        <Group align="flex-start" wrap="nowrap" gap="md" p="md" h="90vh">
            <Card withBorder radius="md" padding="sm" w={300}>
                <Stack gap={0}>
                    <Group justify="space-between" px="xs" py="xs">
                        <Text fw={600} size="sm">
                            拦截器列表
                        </Text>
                        <Button
                            size="xs"
                            variant="light"
                            leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                            onClick={() => {
                                setCreating(true)
                                setSelectedName(null)
                                closeAiIntro()
                            }}
                        >
                            新增
                        </Button>
                    </Group>
                    <Divider mb={4} />
                    <ScrollArea style={{ height: 'calc(100vh - 240px)' }} scrollbars="y">
                        {loading ? (
                            <Text size="sm" c="dimmed" ta="center" py="md">
                                加载中...
                            </Text>
                        ) : orderedList.length > 0 ? (
                            <DragDropContext onDragEnd={handleDragEnd}>
                                <Droppable droppableId="interceptor-list">
                                    {(provided) => (
                                        <div {...provided.droppableProps} ref={provided.innerRef}>
                                            <Stack gap={2}>
                                                {orderedList.map((item, index) => {
                                                    const codeCount = CODE_FIELD_LIST.filter(
                                                        (field) =>
                                                            item.code?.[field.key]?.trim(),
                                                    ).length
                                                    return (
                                                        <Draggable
                                                            key={item.name}
                                                            draggableId={item.name}
                                                            index={index}
                                                        >
                                                            {(provided, snapshot) => (
                                                                <div
                                                                    ref={provided.innerRef}
                                                                    {...provided.draggableProps}
                                                                    className={
                                                                        snapshot.isDragging
                                                                            ? 'opacity-60'
                                                                            : undefined
                                                                    }
                                                                >
                                                                    <Group gap={0} wrap="nowrap">
                                                                        <ActionIcon
                                                                            variant="transparent"
                                                                            size="sm"
                                                                            {...provided.dragHandleProps}
                                                                        >
                                                                            <RiDraggable
                                                                                size={14}
                                                                                color="var(--ai-color)"
                                                                            />
                                                                        </ActionIcon>
                                                                        <NavLink
                                                                            className="flex-1 rounded-sm"
                                                                            active={
                                                                                !creating &&
                                                                                selectedName ===
                                                                                    item.name
                                                                            }
                                                                            label={item.name}
                                                                            description={
                                                                                item.description?.trim()
                                                                                    || `脚本 ${codeCount}/4`
                                                                            }
                                                                            onClick={() => {
                                                                                setCreating(false)
                                                                                setSelectedName(
                                                                                    item.name,
                                                                                )
                                                                                closeAiIntro()
                                                                            }}
                                                                        />
                                                                    </Group>
                                                                </div>
                                                            )}
                                                        </Draggable>
                                                    )
                                                })}
                                                {provided.placeholder}
                                            </Stack>
                                        </div>
                                    )}
                                </Droppable>
                            </DragDropContext>
                        ) : (
                            <Text size="sm" c="dimmed" ta="center" py="md">
                                暂无拦截器配置
                            </Text>
                        )}
                    </ScrollArea>
                </Stack>

            </Card>

            <Card withBorder radius="md" padding="lg" style={{ flex: 1, display: "flex", flexDirection: "column", height: "calc(100vh - 150px)", minWidth: 0, minHeight: 0 }}>
                {showEditor ? (
                    <Stack gap="md" h="100%" style={{ minHeight: 0 }}>
                        <Group justify="space-between" align="center" wrap="nowrap">
                            <TextInput
                                variant="unstyled"
                                size="xl"
                                placeholder="新增拦截器"
                                value={form.name}
                                onChange={(event) => {
                                    const name = event.currentTarget.value
                                    setForm((prev) => ({ ...prev, name }))
                                }}
                                styles={{
                                    input: {
                                        fontSize: 'var(--mantine-font-size-xl)',
                                        fontWeight: 600,
                                        lineHeight: 1.2,
                                        height: 'auto',
                                        padding: 0,
                                    },
                                }}
                                className="flex-1"
                            />
                            <Group gap="xs">
                                <Button
                                    variant="light"
                                    size="xs"
                                    onClick={toggleParams}
                                >
                                    统一参数
                                </Button>
                                <Group gap={0} wrap="nowrap">
                                    <Button
                                        size="xs"
                                        loading={saving}
                                        onClick={handleSave}
                                        style={{
                                            borderTopRightRadius: 0,
                                            borderBottomRightRadius: 0,
                                        }}
                                    >
                                        保存
                                    </Button>
                                    {!creating && (
                                        <Menu
                                            position="bottom-end"
                                            withArrow
                                            shadow="md"
                                            width={150}
                                        >
                                            <Menu.Target>
                                                <Button
                                                    size="xs"
                                                    px={7}
                                                    aria-label="更多拦截器操作"
                                                    style={{
                                                        borderTopLeftRadius: 0,
                                                        borderBottomLeftRadius: 0,
                                                        borderLeft:
                                                            '1px solid rgba(128, 128, 128, 0.35)',
                                                    }}
                                                >
                                                    <RiArrowDownSLine size={14} />
                                                </Button>
                                            </Menu.Target>
                                            <Menu.Dropdown>
                                                <Menu.Item
                                                    color="red"
                                                    leftSection={
                                                        <RiDeleteBinLine
                                                            size={14}
                                                            color="var(--mantine-color-red-6)"
                                                        />
                                                    }
                                                    onClick={handleDelete}
                                                >
                                                    删除此拦截器
                                                </Menu.Item>
                                            </Menu.Dropdown>
                                        </Menu>
                                    )}
                                </Group>
                            </Group>
                        </Group>

                        <TextInput
                            size="sm"
                            placeholder="描述（可选），场景配置选择该拦截器时会回显"
                            value={form.description}
                            onChange={(event) => {
                                const value = event.currentTarget.value
                                setForm((prev) => ({ ...prev, description: value }))
                            }}
                        />

                        <Collapse in={paramsOpened}>
                            <Card withBorder padding="md" radius="md" mt="xs">
                                <Text size="xs" c="dimmed" mb="sm">
                                    定义该拦截器可接受的参数名及描述，后续场景配置时可提示或选择使用。
                                </Text>
                                <InterceptorParamsEditor
                                    paramList={form.params}
                                    onChange={(params) => setForm((prev) => ({ ...prev, params }))}
                                />
                            </Card>
                        </Collapse>

                        <Divider label="拦截脚本" labelPosition="left" />

                        <Text size="xs" c="dimmed">
                            返回 true 时拦截当前表的 SQL 生成，脚本可通过 context 访问表名、参数等上下文信息。
                        </Text>

<Box style={{ flex: 1, minHeight: 0 }}>
                        <InterceptorCodeEditor
                            code={form.code}
                            theme={editorTheme}
                            onChange={(code) => setForm((prev) => ({ ...prev, code }))}
                        />
                        </Box>
                        <Group justify="flex-end">
                            <Button
                                size="xs"
                                variant="light"
                                leftSection={<RiSparklingLine size={14} />}
                                onClick={handleOpenAiIntro}
                            >
                                AI 分析介绍
                            </Button>
                        </Group>
                    </Stack>
                ) : (
                    <Stack align="center" justify="center" h="60vh" gap="sm">
                        <RiFileCodeLine size={48} color="var(--mantine-color-gray-5)" />
                        <Text c="dimmed">请从左侧选择拦截器查看配置</Text>
                        <Button
                            size="xs"
                            leftSection={<RiAddLine size={14} color="var(--button-color)" />}
                            onClick={() => {
                                setCreating(true)
                                setSelectedName(null)
                                closeAiIntro()
                            }}
                        >
                            新增拦截器
                        </Button>
                    </Stack>
                )}
            </Card>
            <Box
                aria-hidden={!aiIntroOpened}
                style={{
                    width: aiPanelWidth,
                    height: 'calc(100vh - 150px)',
                    flexShrink: 0,
                    minWidth: 0,
                    overflow: 'hidden',
                    opacity: aiIntroOpened ? 1 : 0,
                    transition: 'width 220ms ease, opacity 180ms ease',
                }}
            >
                <Card
                    withBorder
                    radius="md"
                    padding="lg"
                    style={{
                        width: AI_PANEL_WIDTH,
                        height: '100%',
                        display: 'flex',
                        flexDirection: 'column',
                        minWidth: 0,
                    }}
                >
                    {aiIntroOpened && (
                        <Stack gap="sm" style={{flex: 1, minHeight: 0}}>
                            <Group justify="space-between" align="center" wrap="nowrap">
                                <Group gap={6}>
                                    <RiSparklingLine size={16} color="var(--ai-color)" />
                                    <Text size="sm" fw={500}>
                                        AI 分析介绍
                                    </Text>
                                </Group>
                                <ActionIcon
                                    size="sm"
                                    variant="subtle"
                                    aria-label="关闭 AI 分析介绍"
                                    onClick={closeAiIntro}
                                >
                                    <RiCloseLine size={16} />
                                </ActionIcon>
                            </Group>
                            <Box style={{flex: 1, minHeight: 0}}>
                                {aiIntroLoading && !aiIntro ? (
                                    <Group justify="center" py="xl" gap="sm">
                                        <Loader size="sm" />
                                        <Text size="sm" c="dimmed">
                                            AI 正在分析拦截器脚本...
                                        </Text>
                                    </Group>
                                ) : aiIntroError ? (
                                    <Text size="sm" c="red">
                                        {aiIntroError}
                                    </Text>
                                ) : aiIntro ? (
                                    <ScrollArea h="100%" type="auto" offsetScrollbars>
                                        <Text
                                            size="sm"
                                            style={{whiteSpace: 'pre-wrap', lineHeight: 1.7}}
                                        >
                                            {aiIntro}
                                        </Text>
                                    </ScrollArea>
                                ) : null}
                            </Box>
                            <Group justify="flex-end">
                                <Button
                                    variant="light"
                                    size="xs"
                                    leftSection={<RiRefreshLine size={14} />}
                                    loading={aiIntroLoading}
                                    onClick={() => void requestAiIntro(true)}
                                >
                                    重新分析
                                </Button>
                                <Button size="xs" onClick={closeAiIntro}>
                                    关闭
                                </Button>
                            </Group>
                        </Stack>
                    )}
                </Card>
            </Box>
        </Group>
    )
}
