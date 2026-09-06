import {$axios} from '@/utils/init-axios'

export interface InterceptorCode {
    'data-full'?: string
    'data-diff'?: string
    'structure-full'?: string
    'structure-diff'?: string
}

export interface InterceptorConfig {
    name: string
    rawName?: string
    sort: number
    code: InterceptorCode
    params: Record<string, string>
    description?: string
}

export const interceptorApis = {
    async getList() {
        const res = await $axios.get<InterceptorConfig[]>('/api/db-sync-interceptor/list')
        return res.data
    },

    async save(config: InterceptorConfig) {
        await $axios.post('/api/db-sync-interceptor', config)
    },

    async updateSort(names: string[]) {
        await $axios.post('/api/db-sync-interceptor/sort', { names })
    },

    async getOptions() {
        const res = await $axios.get<InterceptorOption[]>('/api/db-sync-interceptor/options')
        return res.data
    },

    async remove(name: string) {
        await $axios.delete(`/api/db-sync-interceptor/${encodeURIComponent(name)}`)
    },
}

export interface InterceptorOption {
    name: string
    params?: Record<string, string>
    description?: string
}
