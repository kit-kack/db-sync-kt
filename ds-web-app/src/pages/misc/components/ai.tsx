import { configApis } from '@/api/config'
import type { AiConfig } from '@/api/ai'
import {
    Autocomplete,
    Button,
    Box,
    Container,
    Divider,
    Grid,
    Group,
    Paper,
    PasswordInput,
    Select,
    Stack,
    Text,
    ThemeIcon,
} from '@mantine/core'
import { useForm } from '@mantine/form'
import { notifications } from '@mantine/notifications'
import { useMount } from 'ahooks'
import { RiMessageAi3Line } from '@remixicon/react'
import { useState } from 'react'
import { PromptsPage } from './prompts'

const aiPlatformPresets = [
    'https://api.openai.com/v1',
    'https://api.deepseek.com/v1',
    'https://dashscope.aliyuncs.com/compatible-mode/v1',
]

export function AiPage() {
    const form = useForm<AiConfig>({
        initialValues: {
            url: '',
            apiKey: '',
            model: '',
        },
        validate: {
            url: (value) => {
                const url = value.trim().replace(/\/+$/, '')
                if (!url) return '请输入AI平台地址'
                if (!/^https?:\/\//i.test(url)) return 'AI平台地址需以 http:// 或 https:// 开头'
                if (url.includes('{{prompt}}')) return '请填写OpenAI v1地址，不支持网页聊天地址'
                if (!url.endsWith('/v1')) return '请输入OpenAI v1地址，如 https://api.openai.com/v1'
                return null
            },
            model: (value) => (value ? null : '请选择模型'),
        },
    })
    const [saving, setSaving] = useState(false)
    const [modelOptions, setModelOptions] = useState<string[]>([])
    const [loadingModels, setLoadingModels] = useState(false)

    async function loadModels(
        urlValue: string,
        apiKeyValue: string,
        keepModel?: string,
        silent = false,
    ) {
        const cleanUrl = urlValue.trim().replace(/\/+$/, '')
        if (!cleanUrl) {
            if (!silent) {
                notifications.show({ message: '请先填写AI平台地址', color: 'yellow' })
            }
            return
        }
        if (!/^https?:\/\//i.test(cleanUrl) || !cleanUrl.endsWith('/v1')) {
            if (!silent) {
                notifications.show({
                    message: '请输入OpenAI v1地址，如 https://api.openai.com/v1',
                    color: 'yellow',
                })
            }
            return
        }
        setLoadingModels(true)
        try {
            const models = await configApis.getAiModels({ url: cleanUrl, apiKey: apiKeyValue })
            const currentModel = keepModel ?? form.values.model
            setModelOptions(
                currentModel && !models.includes(currentModel)
                    ? [currentModel, ...models]
                    : models,
            )
            if (!currentModel && models.length === 1) {
                form.setFieldValue('model', models[0])
            }
        } catch (error) {
            console.error(error)
        } finally {
            setLoadingModels(false)
        }
    }

    useMount(() => {
        configApis.getConfig<Partial<AiConfig>>('ai').then((res) => {
            if (Object.keys(res).length > 0) {
                const loaded = {
                    url: res.url ?? '',
                    apiKey: res.apiKey ?? '',
                    model: res.model ?? '',
                }
                form.setValues(loaded)
                if (loaded.model) {
                    setModelOptions([loaded.model])
                }
                const cleanUrl = loaded.url.trim().replace(/\/+$/, '')
                if (/^https?:\/\//i.test(cleanUrl) && cleanUrl.endsWith('/v1')) {
                    loadModels(loaded.url, loaded.apiKey, loaded.model, true)
                }
            }
        })
    })

    const handleSubmit = form.onSubmit(async (values) => {
        setSaving(true)
        try {
            await configApis.saveConfig({
                item: 'ai',
                json: {
                    url: values.url.trim().replace(/\/+$/, ''),
                    apiKey: values.apiKey.trim(),
                    model: (values.model || '').trim(),
                },
            })
            notifications.show({
                message: '保存成功',
            })
        } catch (error) {
            console.error(error)
        } finally {
            setSaving(false)
        }
    })

    return (
        <Container size="xl" py="xl">
            <Grid gutter="lg" align="flex-start">
                <Grid.Col span={{ base: 12, md: 4 }}>
                    <Paper withBorder radius="lg" p="lg">
                        <Stack gap="lg">
                            <Group gap="sm" wrap="nowrap" align="flex-start">
                                <ThemeIcon size={36} radius="md" variant="light">
                                    <RiMessageAi3Line size={18} />
                                </ThemeIcon>
                                <Box style={{ flex: 1, minWidth: 0 }}>
                                    <Text size="md" fw={600}>
                                        AI 平台
                                    </Text>
                                    <Text size="xs" c="dimmed" mt={2}>
                                        配置全局模型服务，供场景版本差异分析等功能使用。
                                    </Text>
                                </Box>
                            </Group>
                            <Divider />
                            <form onSubmit={handleSubmit}>
                                <Stack gap="md">
                                    <Autocomplete
                                        inputWrapperOrder={['label', 'error', 'input', 'description']}
                                        label="AI平台地址"
                                        placeholder="https://api.openai.com/v1"
                                        description="请填写 OpenAI v1 基础地址（如 https://api.openai.com/v1），后续接口路径由后端自动拼接"
                                        data={aiPlatformPresets}
                                        required
                                        key={form.key('url')}
                                        {...form.getInputProps('url')}
                                    />
                                    <PasswordInput
                                        label="API Key"
                                        placeholder="请输入API Key"
                                        description="部分平台无需鉴权时可留空；填写后由后端作为 Bearer Token 随请求发送"
                                        key={form.key('apiKey')}
                                        {...form.getInputProps('apiKey')}
                                    />
                                    <Group align="flex-end" gap="sm" wrap="nowrap">
                                        <Select
                                            style={{ flex: 1 }}
                                            label="模型"
                                            placeholder="请点击右侧按钮获取并选择模型"
                                            data={modelOptions}
                                            searchable
                                            required
                                            nothingFoundMessage="暂无可选模型，请点击「获取模型」"
                                            key={form.key('model')}
                                            {...form.getInputProps('model')}
                                        />
                                        <Button
                                            variant="light"
                                            loading={loadingModels}
                                            onClick={() => loadModels(form.values.url, form.values.apiKey)}
                                        >
                                            获取模型
                                        </Button>
                                    </Group>
                                    <Button type="submit" loading={saving} fullWidth mt="xs">
                                        保存
                                    </Button>
                                </Stack>
                            </form>
                        </Stack>
                    </Paper>
                </Grid.Col>
                <Grid.Col span={{ base: 12, md: 8 }}>
                    <Paper withBorder radius="lg" p="lg">
                        <PromptsPage />
                    </Paper>
                </Grid.Col>
            </Grid>
        </Container>
    )
}
