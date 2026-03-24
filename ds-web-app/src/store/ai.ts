import { atom } from 'jotai'
import { atomWithStorage } from 'jotai/utils'

export const $ai = atomWithStorage<AiConfig>('db-sync-ai', {
    pluginEnabled: true,
    url: 'https://www.qianwen.com?q={{prompt}}',
    prompt: {},
    systemPrompt: {},
    userPrompt: {},
})

export interface AiConfig {
    /**
     * 是否启用AI插件
     */
    pluginEnabled?: boolean

    /**
     * 平台地址
     */
    url: string

    /**
     * prompt场景
     */
    prompt: Record<string, string>

    systemPrompt: Record<string, string>
    userPrompt: Record<string, string>
}

export const $windowAiAvailable = atom(async () => {
    return (
        window.ai &&
        window.ai.available &&
        typeof window.ai.available === 'function' &&
        (await window.ai.available())
    )
})
