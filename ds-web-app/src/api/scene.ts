import type { ModuleRootTemplate } from '@/store/module-template'
import type { SceneGroup, SceneInstance } from '@/store/scene'
import { $axios } from '@/utils/init-axios'

export const sceneApis = {
    /** 获取所有场景列表 */
    async getAllGroupList() {
        const res = await $axios.get('/api/scene/all')
        const list = res.data as SceneInstance[]
        const sceneGroupMap = list.reduce(
            (acc, scene) => {
                const key = scene.groupName || '未命名分组'
                const group = acc[key] || {
                    name: key,
                    scenes: [],
                    type: scene.groupName == null ? 'unknown' : void 0,
                }
                group.scenes!.push(scene)
                acc[key] = group
                return acc
            },
            {} as Record<string, SceneGroup>,
        )
        return Object.values(sceneGroupMap)
    },

    /**获取详情 */
    async details(id: string) {
        const scene = (await $axios.get<SceneInstance>(`/api/scene/detail/${id}`)).data
        return scene
    },

    async getInitData() {
        const data = (await $axios.get('/api/scene/info')).data as SceneFormInfo
        return data
    },

    async saveScene(scene: Partial<SceneInstance>): Promise<SceneInstance> {
        const res = await $axios.post('/api/scene', scene)
        return res.data
    },

    async deleteScene(sceneId: string) {
        const res = await $axios.delete(`/api/scene/${sceneId}`)
        return res.data
    },

    async getScenePwd(sceneId: string, env: 'TEST' | 'DEV'): Promise<string> {
        const res = await $axios.get(`/api/scene/pwd/${sceneId}/${env}`)
        return res.data
    },

    async changeScenePwd(params: { sceneId: string; env: 'TEST' | 'DEV'; pwd: string }) {
        const res = await $axios.post(`/api/scene/pwd`, params)
        return res.data
    },
}

export interface SceneFormInfo {
    templateList: ModuleRootTemplate[]
    groupList: string[]
}
