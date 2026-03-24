import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import { useAtomValue } from 'jotai'
import { $ai, $windowAiAvailable } from '@/store/ai'
import { notifications } from '@mantine/notifications'
import { Textarea } from '@mantine/core'
import { useState } from 'react'
import { useCopy } from '@/hooks/useCopy'
import type { AiAction } from '../type'
import { useDebounceFn } from 'ahooks'
import type OpenAI from 'openai'

declare global {
    interface Window {
        openedAiWindow: WindowProxy | null
    }
}

export function useAiAction(props: AiAction) {
    const ai = useAtomValue($ai)
    const isWindowAiAvailable = useAtomValue($windowAiAvailable)
    const { copy } = useCopy()

    const [isAiTriggered, setIsAiTriggered] = useState(false)

    const { run: triggerAiAction } = useDebounceFn(
        async () => {
            if (!isWindowAiAvailable || !ai.pluginEnabled) {
                return
            }

            let systemPrompt = ai.systemPrompt[props.feature] || props.prompt.system
            if (systemPrompt) {
                const result = props.produce(systemPrompt, 'system')
                if (result === false) {
                    return
                }
                systemPrompt = result as string
            }
            let userPrompt = ai.userPrompt[props.feature] || props.prompt.user
            if (userPrompt) {
                const result = props.produce(userPrompt, 'user')
                if (result === false) {
                    return
                }
                userPrompt = result as string
            }
            if (!(systemPrompt || userPrompt)) {
                return
            }

            const messages: OpenAI.ChatCompletionMessageParam[] = []
            if (systemPrompt) {
                messages.push({
                    role: 'system',
                    content: systemPrompt,
                })
            }
            if (userPrompt) {
                messages.push({
                    role: 'user',
                    content: userPrompt,
                })
            }

            // triggerd
            setIsAiTriggered(true)

            try {
                const response = await window.ai.generateText({
                    messages: messages,
                    tools: props.prompt.tools,
                })
                props.processWhenHasExtension(response)
            } finally {
                setIsAiTriggered(false)
            }
        },
        {
            wait: props.extra?.debounce || 500,
        },
    )

    /**
     * 打开Ai窗口
     */
    function openAiWindow() {
        const prompt = ai.prompt[props.feature] || props.prompt.normal
        const finalPrompt = props.produce(prompt, 'normal')
        if (finalPrompt === false) {
            return
        }
        copy(finalPrompt)

        const url = ai.url
        let finalUrl = url
        if (!url.includes('{{prompt}}')) {
            notifications.show({
                title: '提示词已复制',
                message: '请手动粘贴至AI平台',
            })
        } else {
            finalUrl = url.replace('{{prompt}}', encodeURIComponent(finalPrompt))
            if (url.length > 1000) {
                notifications.show({
                    title: '提示词已复制',
                    message: '由于参数过长请手动粘贴至AI平台',
                })
                finalUrl = url
            }
        }
        const openedAiWindow = window.open(finalUrl, 'ai_' + url, 'popup=true,width=800,height=600')
        if (window.openedAiWindow != null && window.openedAiWindow != openedAiWindow) {
            window.openedAiWindow.close()
        }
        window.openedAiWindow = openedAiWindow
    }

    function openResolveAiResultModal() {
        showConfirmModal((options) => ({
            title: '解析AI结果',
            labels: { confirm: '解析', cancel: '取消' },
            size: 'md',

            children: <AiResultModal {...props} {...options} />,
        }))
    }

    return {
        openAiWindow,
        openResolveAiResultModal,
        isWindowAiAvailable,
        isAiTriggered,
        triggerAiAction,
    }
}

function AiResultModal(props: AiAction & ModalConfirmOptionsOrProps<void>) {
    const [result, setResult] = useState('')

    props.useConfirm(async () => {
        props.processWhenNoExtension(result)
    }, [result])

    return (
        <form>
            <Textarea
                placeholder="将Ai的解析结果粘贴到这里"
                autosize
                minRows={10}
                maxRows={10}
                onChange={(e) => setResult(e.target.value)}
            />
        </form>
    )
}
