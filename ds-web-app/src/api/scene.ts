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
        return (await $axios.get<SceneInstance>(`/api/scene/detail/${id}`)).data
    },
}
