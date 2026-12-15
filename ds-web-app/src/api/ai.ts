import { $axios } from '@/utils/init-axios'

export interface AiConfig {
    /** AI 平台接口地址（OpenAI v1 基础地址，如 https://api.openai.com/v1） */
    url: string
    apiKey: string
    model: string
}

export interface AiDictCodeResult {
    codes: Record<string, string>
}

export const aiApis = {
    async generateDictCodes(sceneId: string | undefined, dictList: string[]) {
        const res = await $axios.post<AiDictCodeResult>('/api/ai/dict-codes', {
            sceneId,
            dictList,
        })
        return res.data
    },
}
