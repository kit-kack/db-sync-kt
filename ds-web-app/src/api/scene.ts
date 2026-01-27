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
        // mock
        return {
            ...scene,
            conf: {
                test: {
                    host: '192.168.1.100',
                    port: '3306',
                    user: 'root',
                    password: '123456',
                    dialect: 'mysql',
                    schema: 'test',
                    jdbcUrl: 'jdbc:mysql://192.168.1.100:3306/test',
                },
                dev: {
                    host: '192.168.1.100',
                    port: '3306',
                    user: 'root',
                    password: '123456',
                    dialect: 'oracle',
                    catalog: 'root',
                    jdbcUrl: 'jdbc:oracle:thin:@localhost:1521:XE',
                },
                tables: [
                    { tableName: 'test', supportData: true, supportStructure: true, rules: {} },
                    { tableName: 'test2', supportData: true, supportStructure: true, rules: {} },
                ],
            },
        }
    },
}
