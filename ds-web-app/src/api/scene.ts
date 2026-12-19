import type { ModuleRootTemplate } from '@/pages/modules/type'
import type { SceneGroup, SceneInstance } from '@/store/scene'
import type { TypeMappingConfig } from '@/utils/scene/configuration-def'
import type { Table } from '@/utils/scene/database'
import { $axios } from '@/utils/init-axios'

export interface SceneVisitor {
    username: string
    realname?: string
    avatarUrl?: string
    ip: string
    current: boolean
}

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

    /** 上报访问场景模块并获取在线访问用户列表 */
    async visitScene(sceneId: string, module: string) {
        const res = await $axios.post<SceneVisitor[]>(`/api/scene/${sceneId}/visit/${module}`)
        return res.data
    },

    /** 获取详情 */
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

    /** 导出场景配置（仅管理员） */
    async exportScene(sceneId: string): Promise<string> {
        const res = await $axios.get<string>(`/api/scene/${sceneId}/export`, {
            responseType: 'text',
            transformResponse: [(data) => data],
        })
        return res.data
    },

    /** 导入场景配置（仅管理员） */
    async importScene(yaml: string): Promise<SceneInstance> {
        const res = await $axios.post<SceneInstance>('/api/scene/import', { yaml })
        return res.data
    },

    async getScenePwd(sceneId: string, env: 'TEST' | 'DEV'): Promise<string> {
        const res = await $axios.get(`/api/scene/pwd/${sceneId}/${env}`)
        return res.data
    },

    /** 获取内置类型映射配置（源方言 -> 目标方言 -> 源类型 -> 目标类型模板） */
    async getBuiltinTypeMappings(): Promise<TypeMappingConfig> {
        const res = await $axios.get<TypeMappingConfig>('/api/type-mapping/builtin')
        return res.data
    },

    async loadTableData(sceneId: string, env: 'TEST' | 'DEV') {
        const res = await $axios.post<Table[]>(`/api/dbsync/load-table`, {
            sceneId,
            env,
        })
        return res.data
    },

    async loadConf<T>(sceneId: string, conf: 'main' | 'test' | 'dev'): Promise<T> {
        const res = await $axios.get<T>(`/api/scene/${sceneId}/conf/${conf}`)
        return res.data
    },

    async saveConf<T>(sceneId: string, conf: 'main' | 'test' | 'dev', configuration: T) {
        const res = await $axios.post(`/api/scene/${sceneId}/conf/${conf}`, configuration)
        return res.data
    },

    async loadTableList(sceneId: string, env: 'TEST' | 'DEV') {
        const res = await $axios.post<Table[]>(`/api/dbsync/load-table`, { sceneId, env })
        return res.data
    },

    async testConnection(params: {
        jdbcUrl: string
        driverClassName: string
        username: string
        password?: string
        schema?: string
        dialect: string
    }) {
        const res = await $axios.post<{ success: boolean; message: string }>(
            `/api/dbsync/test-connection`,
            params,
        )
        return res.data
    },
}

export interface SceneFormInfo {
    templateList: ModuleRootTemplate[]
    groupList: string[]
}
