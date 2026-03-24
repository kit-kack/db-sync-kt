import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import {
    ActionIcon,
    Anchor,
    Autocomplete,
    type AutocompleteProps,
    Badge,
    Button,
    Code,
    Group,
    InputWrapper,
    Stack,
    Switch,
    Tabs,
    Text,
    Textarea,
    Tooltip,
} from '@mantine/core'
import { RiMessageAi3Line } from '@remixicon/react'
import { CacheableIco } from '../CacheableIco'
import ExtensionIcon from '@assets/better-window-ai-extension.svg?react'
import { useAtom } from 'jotai'
import { $ai, $windowAiAvailable } from '@/store/ai'
import { useState } from 'react'
import { store } from '@/store'
import type { AiAction } from './type'

const aiUrlList = [
    'https://www.qianwen.com?q={{prompt}}',
    'https://www.doubao.com/chat',
    'https://chat.deepseek.com',
    'https://yuanbao.tencent.com/chat',
    'https://chat.z.ai?q={{prompt}}',
    'https://copilot.microsoft.com',
    'https://gemini.google.com/app?hl=zh-CN',
    'https://chatgpt.com?q={{prompt}}',
]

function AiConfigModal(
    props: AiAction & ModalConfirmOptionsOrProps<void> & { isAiExtensionEnabled: boolean },
) {
    const [ai, setAi] = useAtom($ai)
    const [localAiUrl, setLocalAiUrl] = useState(ai.url)
    const [pluginEnabled, setPluginEnabled] = useState(ai.pluginEnabled !== false)
    const [nowPrompt, setNowPrompt] = useState(ai.prompt[props.feature] || props.prompt.normal)
    const [nowSystemPrompt, setNowSystemPrompt] = useState(
        ai.systemPrompt[props.feature] || props.prompt.system || '',
    )

    const [nowUserPrompt, setNowUserPrompt] = useState(
        ai.userPrompt[props.feature] || props.prompt.user || '',
    )

    const renderAutocompleteOption: AutocompleteProps['renderOption'] = ({ option }) => (
        <Group gap="sm">
            <CacheableIco url={option.value} size="16">
                <RiMessageAi3Line size="16" />
            </CacheableIco>
            <Text>{option.value}</Text>
        </Group>
    )

    props.useConfirm(async () => {
        setAi({
            pluginEnabled,
            url: localAiUrl,
            prompt: {
                ...ai.prompt,
                [props.feature]: nowPrompt,
            },
            systemPrompt: {
                ...ai.systemPrompt,
                [props.feature]: nowSystemPrompt,
            },
            userPrompt: {
                ...ai.userPrompt,
                [props.feature]: nowUserPrompt,
            },
        })
    }, [pluginEnabled, localAiUrl, nowPrompt, nowSystemPrompt, nowUserPrompt, props.feature])

    return (
        <Tabs defaultValue={props.isAiExtensionEnabled ? 'enhanced' : 'normal'}>
            <Tabs.List>
                <Tabs.Tab value="normal">基本</Tabs.Tab>
                <Tabs.Tab
                    value="enhanced"
                    leftSection={<ExtensionIcon width="16" height="16" />}
                    disabled={!props.isAiExtensionEnabled}
                >
                    使用
                    {props.isAiExtensionEnabled ? (
                        'AI插件'
                    ) : (
                        <Anchor
                            href="https://github.com/kit-kack/better-window-ai/releases"
                            size="sm"
                            target="_blank"
                        >
                            AI插件
                        </Anchor>
                    )}
                </Tabs.Tab>
            </Tabs.List>

            <Tabs.Panel value="enhanced">
                <form className="px-4 py-2 max-h-[50vh] overflow-y-auto">
                    <Stack gap="xs">
                        <Switch
                            label="启用AI插件"
                            description="关闭后将使用浏览器跳转方式"
                            checked={pluginEnabled}
                            onChange={(e) => setPluginEnabled(e.currentTarget.checked)}
                        />
                        <Textarea
                            label={
                                <Group gap="xs" align="center">
                                    <Badge>System</Badge>
                                    <Button
                                        variant="transparent"
                                        color="red"
                                        size="sm"
                                        onClick={() =>
                                            setNowSystemPrompt(props.prompt.system || '')
                                        }
                                    >
                                        重置
                                    </Button>
                                </Group>
                            }
                            inputWrapperOrder={['label', 'input', 'description']}
                            value={nowSystemPrompt}
                            autosize
                            minRows={5}
                            maxRows={5}
                            onChange={(e) => setNowSystemPrompt(e.target.value)}
                            description={props.prompt.tips?.system}
                            disabled={!pluginEnabled}
                        />
                        <Textarea
                            label={
                                <Group gap="xs" align="center">
                                    <Badge>User</Badge>
                                    <Button
                                        variant="transparent"
                                        color="red"
                                        size="sm"
                                        onClick={() => setNowUserPrompt(props.prompt.user || '')}
                                    >
                                        重置
                                    </Button>
                                </Group>
                            }
                            inputWrapperOrder={['label', 'input', 'description']}
                            value={nowUserPrompt}
                            autosize
                            minRows={5}
                            maxRows={5}
                            onChange={(e) => setNowUserPrompt(e.target.value)}
                            description={props.prompt.tips?.user}
                            disabled={!pluginEnabled}
                        />
                        {props.prompt.tools && (
                            <InputWrapper
                                inputWrapperOrder={['label', 'input', 'description']}
                                label={<Badge>Function Call</Badge>}
                                description={props.prompt.tips?.tools}
                            >
                                <Code block>{JSON.stringify(props.prompt.tools, null, 2)}</Code>
                            </InputWrapper>
                        )}
                    </Stack>
                </form>
            </Tabs.Panel>

            <Tabs.Panel value="normal">
                <form className="px-4 py-2">
                    <Autocomplete
                        className="mb-4"
                        label="AI 平台地址"
                        description="如果该AI平台支持地址传参，请使用内置变量{{prompt}}"
                        placeholder="AI URL"
                        data={aiUrlList}
                        renderOption={renderAutocompleteOption}
                        value={localAiUrl}
                        onChange={setLocalAiUrl}
                        inputWrapperOrder={['label', 'input', 'description']}
                        leftSection={
                            <CacheableIco url={localAiUrl} size="16">
                                <RiMessageAi3Line size="16" />
                            </CacheableIco>
                        }
                    />

                    <Textarea
                        label={
                            <Group gap="xs" align="center">
                                <span>Prompt：{props.feature}</span>
                                <Button
                                    variant="transparent"
                                    color="red"
                                    size="sm"
                                    onClick={() => setNowPrompt(props.prompt.normal)}
                                >
                                    重置
                                </Button>
                            </Group>
                        }
                        placeholder="Feature Prompt"
                        inputWrapperOrder={['label', 'input', 'description']}
                        value={nowPrompt}
                        autosize
                        minRows={10}
                        maxRows={10}
                        description={props.prompt.tips?.normal}
                        onChange={(e) => setNowPrompt(e.target.value)}
                    />
                </form>
            </Tabs.Panel>
        </Tabs>
    )
}

export function AiConfigButton(props: AiAction) {
    async function editAiConfig() {
        const isAiExtensionEnabled = await store.get($windowAiAvailable)
        showConfirmModal((options) => ({
            title: 'AI配置',
            size: 'max(500px, 50vw)',
            children: (
                <AiConfigModal
                    {...options}
                    {...props}
                    isAiExtensionEnabled={isAiExtensionEnabled}
                />
            ),
        }))
    }
    return (
        <Tooltip label="AI配置">
            <ActionIcon onClick={editAiConfig}>
                <RiMessageAi3Line size="16" color="var(--ai-color)" />
            </ActionIcon>
        </Tooltip>
    )
}
