import { configApis } from '@/api/config'
import type { AiPromptTemplate } from '@/api/config'
import { $theme } from '@/store/ui'
import { Editor } from '@monaco-editor/react'
import {
    Badge,
    Box,
    Button,
    Center,
    Divider,
    Group,
    Loader,
    Stack,
    Tabs,
    Text,
    ThemeIcon,
} from '@mantine/core'
import { modals } from '@mantine/modals'
import { notifications } from '@mantine/notifications'
import { RiQuillPenLine, RiRefreshLine } from '@remixicon/react'
import { useMount } from 'ahooks'
import { useAtomValue } from 'jotai'
import { useState } from 'react'

export function PromptsPage() {
    const theme = useAtomValue($theme)
    const [templates, setTemplates] = useState<AiPromptTemplate[]>([])
    const [contents, setContents] = useState<Record<string, string>>({})
    const [selectedKey, setSelectedKey] = useState<string | null>(null)
    const [loading, setLoading] = useState(true)
    const [savingKey, setSavingKey] = useState<string | null>(null)

    function applyList(list: AiPromptTemplate[]) {
        setTemplates(list)
        setContents(Object.fromEntries(list.map((item) => [item.key, item.content])))
        setSelectedKey((prev) =>
            prev && list.some((item) => item.key === prev) ? prev : list[0]?.key ?? null,
        )
    }

    async function loadTemplates() {
        setLoading(true)
        try {
            applyList(await configApis.getAiPromptTemplates())
        } catch (error) {
            // 错误提示由 axios 拦截器统一处理
        } finally {
            setLoading(false)
        }
    }

    useMount(() => {
        void loadTemplates()
    })

    const selected = templates.find((item) => item.key === selectedKey) ?? null
    const currentContent = selectedKey ? contents[selectedKey] ?? '' : ''
    const dirty = !!selected && currentContent !== selected.content

    async function saveTemplate(key: string, content: string) {
        setSavingKey(key)
        try {
            const list = await configApis.saveAiPromptTemplates([{ key, content }])
            applyList(list)
            notifications.show({ message: '提示词模板已保存' })
        } catch (error) {
            // 错误提示由 axios 拦截器统一处理
        } finally {
            setSavingKey(null)
        }
    }

    function handleReset() {
        if (!selected) return
        const target = selected
        modals.openConfirmModal({
            title: '恢复默认提示词',
            centered: true,
            children: (
                <Text size="sm">
                    确定将提示词模板「{target.name}」恢复为默认内容吗？
                </Text>
            ),
            labels: { confirm: '恢复默认', cancel: '取消' },
            confirmProps: { color: 'orange' },
            onConfirm: async () => {
                await saveTemplate(target.key, target.defaultContent)
            },
        })
    }

    if (loading) {
        return (
            <Center py="xl">
                <Loader size="sm" />
            </Center>
        )
    }

    if (!selected) {
        return (
            <Center py="xl">
                <Text c="dimmed">暂无提示词模板</Text>
            </Center>
        )
    }

    return (
        <Stack gap="md">
            <Group gap="sm" wrap="nowrap" align="flex-start">
                <ThemeIcon size={36} radius="md" variant="light">
                    <RiQuillPenLine size={18} />
                </ThemeIcon>
                <Box style={{ flex: 1, minWidth: 0 }}>
                    <Text size="md" fw={600}>
                        提示词模板
                    </Text>
                    <Text size="xs" c="dimmed" mt={2}>
                        所有场景共享这里保存的提示词，未自定义时使用内置默认模板。
                    </Text>
                </Box>
            </Group>
            <Divider />
            <Tabs
                value={selectedKey}
                onChange={(value) => {
                    if (value) setSelectedKey(value)
                }}
            >
                <Tabs.List>
                    {templates.map((template) => (
                        <Tabs.Tab
                            key={template.key}
                            value={template.key}
                            rightSection={
                                template.customized ? (
                                    <Badge size="xs" variant="light" color="blue">
                                        已自定义
                                    </Badge>
                                ) : null
                            }
                        >
                            {template.name}
                        </Tabs.Tab>
                    ))}
                </Tabs.List>
            </Tabs>
            <Stack gap={6}>
                <Group gap={8} align="center">
                    <Text fw={500}>{selected.name}</Text>
                    {selected.customized ? (
                        <Badge size="xs" variant="light" color="blue">
                            已自定义
                        </Badge>
                    ) : (
                        <Badge size="xs" variant="light" color="gray">
                            使用默认
                        </Badge>
                    )}
                </Group>
                <Text size="xs" c="dimmed">
                    {selected.description}
                </Text>
                {selected.variables.length > 0 && (
                    <Text size="xs" c="dimmed">
                        可用内置变量：
                        {selected.variables.map((variable) => `<${variable}>`).join('、')}
                    </Text>
                )}
            </Stack>
            <Box
                style={{
                    border: '1px solid var(--mantine-color-default-border)',
                    borderRadius: 'var(--mantine-radius-md)',
                    overflow: 'hidden',
                }}
            >
                <Editor
                    height="400px"
                    language="markdown"
                    theme={theme === 'dark' ? 'vs-dark' : 'light'}
                    value={currentContent}
                    onChange={(value) => {
                        if (selectedKey) {
                            setContents((prev) => ({
                                ...prev,
                                [selectedKey]: value || '',
                            }))
                        }
                    }}
                    options={{
                        minimap: { enabled: false },
                        fontSize: 13,
                        wordWrap: 'on',
                        automaticLayout: true,
                        scrollBeyondLastLine: false,
                    }}
                />
            </Box>
            <Group justify="space-between">
                <Button
                    variant="subtle"
                    leftSection={<RiRefreshLine size={14} />}
                    disabled={!selected.customized && !dirty}
                    loading={savingKey === selected.key}
                    onClick={handleReset}
                >
                    恢复默认
                </Button>
                <Button
                    loading={savingKey === selected.key}
                    disabled={!dirty || !currentContent.trim()}
                    onClick={() => void saveTemplate(selected.key, currentContent)}
                >
                    保存
                </Button>
            </Group>
        </Stack>
    )
}
