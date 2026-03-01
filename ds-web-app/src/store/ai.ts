import { atomWithStorage } from 'jotai/utils'

export const $ai = atomWithStorage<AiConfig>('ai', {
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
