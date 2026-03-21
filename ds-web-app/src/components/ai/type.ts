import type OpenAI from 'openai'

/**
 * AI提示词
 */
export interface AiPrompt {
    /**
     * 无插件模式下的提示词
     */
    normal: string
    /**
     * 插件模式下：系统提示词
     */
    system?: string
    /**
     * 插件模式下：用户提示词
     */
    user?: string
    /**
     * 插件模式下：function call工具定义
     */
    tools?: OpenAI.ChatCompletionTool[]

    /**
     * 提示信息
     */
    tips?: Partial<Record<'normal' | 'system' | 'user' | 'tools', string>>
}

export interface AiAction {
    /** 功能点 */
    feature: string
    /** 提示词 */
    prompt: AiPrompt
    /**
     * 生成提示语
     * @param promptTemplate 提示语模板
     * @returns 当返回false时，表示取消生成，不进行后续操作
     */
    produce: (promptTemplate: string, type: 'normal' | 'system' | 'user') => string | false
    /**
     * 对生成结果进行处理
     * @param result 生成结果
     */
    processWhenNoExtension: (result: string) => void

    /**
     * 对生成结果进行处理
     * @param result 生成结果
     */
    processWhenHasExtension: (result: OpenAI.ChatCompletion) => void

    /**
     * 额外配置
     */
    extra?: {
        /**
         * 节流配置
         */
        debounce?: number
    }
}
