import type { ModuleRootTemplate } from '@/pages/modules/type'
import type { Database, SceneGroup, SceneInstance } from '@/store/scene'
import type { TypeMappingConfig } from '@/utils/scene/configuration-def'
import type { SceneConfiguration } from '@/utils/scene/configuration-def'
import type { Table } from '@/utils/scene/database'
import { $axios } from '@/utils/init-axios'

export interface SceneVisitor {
    username: string
    realname?: string
    avatarUrl?: string
    ip: string
    current: boolean
}

/** 场景历史版本 */
export interface SceneVersion {
    id: string
    sceneId: string
    versionNo: number
    remark?: string
    operator?: string
    createTime?: string
    /** 是否为当前最新版本 */
    current: boolean
    /** 仅版本详情返回该字段 */
    configuration?: string
    /** 仅版本详情返回：主配置快照 */
    confMain?: SceneConfiguration
    /** 仅版本详情返回：测试库配置快照 */
    confTest?: Partial<Database>
    /** 仅版本详情返回：开发库配置快照 */
    confDev?: Partial<Database>
}

/** 两个历史版本的 AI 差异分析结果 */
export interface SceneVersionAiDiffResult {
    fromVersionNo: number
    toVersionNo: number
    summary: string
}

/** 场景树重排项：name 为 null 表示未分组 */
export interface SceneGroupOrder {
    name: string | null
    sceneIds: string[]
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

    /** 重排场景与分组顺序（仅管理员） */
    async reorderScenes(groups: SceneGroupOrder[]): Promise<void> {
        await $axios.post('/api/scene/reorder', { groups })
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

    /** 查询场景历史版本列表 */
    async listSceneVersions(sceneId: string): Promise<SceneVersion[]> {
        const res = await $axios.get<SceneVersion[]>(`/api/scene/${sceneId}/version/list`)
        return res.data
    },

    /** 查询场景历史版本详情（含 YAML 配置） */
    async getSceneVersion(sceneId: string, versionNo: number): Promise<SceneVersion> {
        const res = await $axios.get<SceneVersion>(`/api/scene/${sceneId}/version/${versionNo}`)
        return res.data
    },

    /** 删除指定历史版本 */
    async deleteSceneVersion(sceneId: string, versionNo: number): Promise<void> {
        await $axios.delete(`/api/scene/${sceneId}/version/${versionNo}`)
    },

    /** 使用 AI 分析两个历史版本的差异并生成说明 */
    async generateSceneVersionAiDiff(
        sceneId: string,
        fromVersionNo: number,
        toVersionNo: number,
        regenerate = false,
    ): Promise<SceneVersionAiDiffResult> {
        const res = await $axios.post<SceneVersionAiDiffResult>(
            `/api/scene/${sceneId}/version/ai-diff`,
            { fromVersionNo, toVersionNo, regenerate },
        )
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
