import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import type { AiPromptProps } from '../AiConfigButton'
import { useAtomValue } from 'jotai'
import { $ai } from '@/store/ai'
import { notifications } from '@mantine/notifications'
import { Textarea } from '@mantine/core'
import { useState } from 'react'
import { useCopy } from '@/hooks/useCopy'

declare global {
    interface Window {
        openedAiWindow: WindowProxy | null
    }
}

export function useAiAction(props: AiPromptProps) {
    const ai = useAtomValue($ai)
    const { copy } = useCopy()

    /**
     * 打开Ai窗口
     */
    function openAiWindow() {
        const prompt = ai.prompt[props.feature] || props.prompt.default
        const finalPrompt = props.produce(prompt)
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

    return { openAiWindow, openResolveAiResultModal }
}

function AiResultModal(props: AiPromptProps & ModalConfirmOptionsOrProps<void>) {
    const [result, setResult] = useState('')

    props.useConfirm(async () => {
        props.process(result)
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
