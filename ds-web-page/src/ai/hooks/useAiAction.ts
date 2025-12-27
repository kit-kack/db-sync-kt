import { showModal } from '@/utils/showModal'
import { $ai, type AiPromptProps } from '../store'
import { h } from 'vue'
import AiResultModal from '../AiResultModal.vue'
import { useCopyAction } from '@/hooks/useCopyAction'
import { NotifyPlugin } from 'tdesign-vue-next'

declare global {
    interface Window {
        openedAiWindow: WindowProxy | null
    }
}

export function useAiAction(props: AiPromptProps) {
    const copyAction = useCopyAction()

    /**
     * 打开Ai窗口
     */
    function openAiWindow() {
        const prompt = $ai.value.prompt[props.feature] || props.prompt.default
        const finalPrompt = props.produce(prompt)
        copyAction.copy(finalPrompt)

        const url = $ai.value.url
        let finalUrl = url
        if (!url.includes('{{prompt}}')) {
            NotifyPlugin.info({
                title: '提示词已复制',
                content: '请手动粘贴至AI平台',
                placement: 'bottom-right',
            })
        } else {
            finalUrl = url.replace('{{prompt}}', encodeURIComponent(finalPrompt))
            if (url.length > 1000) {
                NotifyPlugin.info({
                    title: '提示词已复制',
                    content: '由于参数过长请手动粘贴至AI平台',
                    placement: 'bottom-right',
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
        showModal((options) => ({
            header: '解析AI结果',
            confirmBtn: '解析',
            body: () =>
                h(AiResultModal, {
                    ...props,
                    ...options,
                }),
        }))
    }

    return { openAiWindow, openResolveAiResultModal }
}
