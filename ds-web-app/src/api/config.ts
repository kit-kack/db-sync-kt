import { $axios } from '@/utils/init-axios'

export const configApis = {
    async getConfig<T>(item: string) {
        const res = await $axios.get<T>('/api/config/' + item)
        return res.data
    },

    async saveConfig(config: { item: string; json: object }) {
        await $axios.post('/api/config', config)
    },

    async getAiModels(params: { url: string; apiKey: string }) {
        const res = await $axios.post<{ models: string[] }>('/api/config/ai/models', params)
        return res.data.models ?? []
    },
}
