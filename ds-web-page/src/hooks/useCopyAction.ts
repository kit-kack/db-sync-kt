import { type Ref, ref } from 'vue'
import { MessagePlugin } from 'tdesign-vue-next'

export interface CopyActionReturn {
    copy: (text: string) => void
    errorContent: Ref<string | null>
}

export function useCopyAction(): CopyActionReturn {
    const errorContent = ref<string | null>(null)

    function copy(text: string) {
        errorContent.value = null
        // 1.是否支持clipboard
        if (navigator.clipboard) {
            navigator.clipboard.writeText(text).then(() => {
                MessagePlugin.success('已复制')
            })
            return
        }
        // 2.是否支持document.execCommand
        const textarea = document.createElement('textarea')
        textarea.style.opacity = '0'
        document.body.appendChild(textarea)
        textarea.value = text
        textarea.select()
        if (document.execCommand('copy')) {
            MessagePlugin.success('已复制')
        } else {
            MessagePlugin.error('当前环境不支持复制功能,请手动复制')
            errorContent.value = text
        }
        document.body.removeChild(textarea)
    }
    return {
        copy,
        errorContent,
    }
}
