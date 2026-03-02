import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import {
    ActionIcon,
    Autocomplete,
    type AutocompleteProps,
    Button,
    Group,
    Text,
    Textarea,
    Tooltip,
} from '@mantine/core'
import { RiMessageAi3Line } from '@remixicon/react'
import { CacheableIco } from '../CacheableIco'
import { useAtom } from 'jotai'
import { $ai } from '@/store/ai'
import { useState } from 'react'

export interface AiPromptProps {
    /** 功能点 */
    feature: string
    /** 提示语 */
    prompt: {
        default: string
        tips?: string
    }
    /**
     * 生成提示语
     * @param promptTemplate 提示语模板
     */
    produce: (promptTemplate: string) => string
    /**
     * 对生成结果进行处理
     * @param result 生成结果
     */
    process: (result: string) => void
}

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

function AiConfigModal(props: AiPromptProps & ModalConfirmOptionsOrProps<void>) {
    const [ai, setAi] = useAtom($ai)
    const [localAiUrl, setLocalAiUrl] = useState(ai.url)
    const [localFeaturePrompt, setLocalFeaturePrompt] = useState(
        ai.prompt[props.feature] || props.prompt.default,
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
            url: localAiUrl,
            prompt: {
                ...ai.prompt,
                [props.feature]: localFeaturePrompt,
            },
        })
    }, [localAiUrl, localFeaturePrompt, props.feature])

    return (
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
                            onClick={() => setLocalFeaturePrompt(props.prompt.default)}
                        >
                            重置
                        </Button>
                    </Group>
                }
                placeholder="Feature Prompt"
                inputWrapperOrder={['label', 'input', 'description']}
                value={localFeaturePrompt}
                autosize
                minRows={10}
                maxRows={10}
                description={props.prompt.tips}
                onChange={(e) => setLocalFeaturePrompt(e.target.value)}
            />
        </form>
    )
}

export function AiConfigButton(props: AiPromptProps) {
    function editAiConfig() {
        showConfirmModal((options) => ({
            title: 'AI平台跳转配置',
            size: 'max(500px, 50vw)',
            children: <AiConfigModal {...options} {...props} />,
        }))
    }
    return (
        <Tooltip label="AI平台跳转配置">
            <ActionIcon onClick={editAiConfig}>
                <RiMessageAi3Line size="16" color="var(--ai-color)" />
            </ActionIcon>
        </Tooltip>
    )
}
