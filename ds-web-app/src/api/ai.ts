import { $axios } from '@/utils/init-axios'
import type { InterceptorCode } from '@/api/interceptor'

export interface AiConfig {
    /** AI 平台接口地址（OpenAI v1 基础地址，如 https://api.openai.com/v1） */
    url: string
    apiKey: string
    model: string
}

export interface AiDictCodeResult {
    codes: Record<string, string>
}

export interface InterceptorAiIntroRequest {
    name?: string
    description?: string
    params?: Record<string, string>
    code?: InterceptorCode
}

export interface InterceptorAiIntroResult {
    intro: string
}

export const aiApis = {
    async generateDictCodes(sceneId: string | undefined, dictList: string[]) {
        const res = await $axios.post<AiDictCodeResult>('/api/ai/dict-codes', {
            sceneId,
            dictList,
        })
        return res.data
    },

    async analyzeInterceptorIntro(
        payload: InterceptorAiIntroRequest,
        regenerate = false,
    ): Promise<InterceptorAiIntroResult> {
        const res = await $axios.post<InterceptorAiIntroResult>(
            '/api/ai/interceptor-intro',
            { ...payload, regenerate },
        )
        return res.data
    },
}
