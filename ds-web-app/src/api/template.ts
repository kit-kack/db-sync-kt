import type { LookupConfig } from '@/pages/modules/type'
import { $axios } from '@/utils/init-axios'

export const templateApis = {
    /**
     * 查看模板
     */
    async viewTemplate(params: { sceneId: string; domain: string; lookup: string }) {
        const res = await $axios.post<LookupConfig | null>(`/api/template/view`, params)
        return res.data
    },

    /**
     * 保存模板
     */
    async saveTemplate(params: LookupConfig) {
        await $axios.post<string>(`/api/template/edit`, params)
    },

    /**
     * 当前模块所有方案
     */
    async getModuleAllProfiles(domain: string) {
        const res = await $axios.get<string[]>('/api/template/allProfile', {
            params: { domain },
        })
        return res.data
    },

    /**
     * 保存方案
     */
    async saveAsProfile(params: { sceneId: string; domain: string; templateProfileToAdd: string }) {
        await $axios.post(`/api/template/saveAsProfile`, null, {
            params,
        })
    },
}
