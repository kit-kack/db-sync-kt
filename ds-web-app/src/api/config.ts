import { $axios } from '@/utils/init-axios'

export interface AiPromptTemplate {
    key: string
    name: string
    description: string
    variables: string[]
    content: string
    defaultContent: string
    customized: boolean
}

export const configApis = {
    async getConfig<T>(item: string) {
        const res = await $axios.get<T>('/api/config/' + item)
        return res.data
    },

    async saveConfig(config: { item: string; json: object }) {
        await $axios.post('/api/config', config)
    },

    /** 获取全局 AI 提示词模板 */
    async getAiPromptTemplates(): Promise<AiPromptTemplate[]> {
        const res = await $axios.get<AiPromptTemplate[]>('/api/config/ai/prompts')
        return res.data
    },

    /** 保存全局 AI 提示词模板 */
    async saveAiPromptTemplates(
        templates: { key: string; content: string }[],
    ): Promise<AiPromptTemplate[]> {
        const res = await $axios.post<AiPromptTemplate[]>('/api/config/ai/prompts', {
            templates,
        })
        return res.data
    },

    async getAiModels(params: { url: string; apiKey: string }) {
        const res = await $axios.post<{ models: string[] }>('/api/config/ai/models', params)
        return res.data.models ?? []
    },
}
