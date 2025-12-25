import { useLocalStorage } from '@vueuse/core'

export const $ai = useLocalStorage<AiConfig>('ai', {
    url: 'https://www.qianwen.com?q={{prompt}}',
    prompt: {},
})

export interface AiConfig {
    /**
     * 平台地址
     */
    url: string

    /**
     * prompt场景
     */
    prompt: Record<string, string>
}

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
