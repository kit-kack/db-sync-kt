import { atom } from 'jotai'
import type { ModuleRootTemplate } from './module-template'
import type { DatasourceItem, SceneConfiguration } from '@/utils/scene/configuration-def'
import { parseJdbcUrl } from '@/utils/scene/parseJdbcUrl'
import { initPaths } from '@/utils/paths'
import { parseConfiguration, stringifyConfiguration } from '@/utils/scene/runtime-configuration'
import { store } from '.'
import { sceneApis } from '@/api/scene'

export interface SceneGroup {
    name: string
    type?: string
    scenes?: SceneInstance[]
}

export interface SceneInstance {
    id: string
    name: string
    groupName?: string
    configuration: string
    local?: SceneInstance
    bgId?: string
    policy?: string
    logoId?: string
    sort?: number
    conf: SceneConfiguration
    // runtime property
    // runningSessionKey: RunningSessionKey
    // status: DbSyncStatus | null
    moduleList?: ModuleRootTemplate[]
}

export interface Database extends DatasourceItem {
    host: string
    port: string
    password?: string
    catalog?: string
}

export interface TableItem {
    tableName: string
    supportData: boolean
    supportStructure: boolean
    rules: any
}

export const $initScene = atom<SceneInstance>({} as SceneInstance)
export const $nowScene = atom<SceneInstance>({} as SceneInstance)
export const $sceneId = atom((get) => get($initScene).id)

export const $nowConfiguration = atom<string>('')

export const $nowDebouncedConfiguration = atom(
    (get) => {
        return get($nowConfiguration)
    },
    (get, set, configuration: string) => {
        set($nowConfiguration, configuration)
        // 清除上一次的定时器
        clearTimeout(($nowDebouncedConfiguration as any)._timer)
        // 设置新的定时器
        ;($nowDebouncedConfiguration as any)._timer = setTimeout(() => {
            const conf = parseConfiguration(configuration) || {}
            const newSceneInstance = structuredClone(get($nowScene))
            newSceneInstance.conf = conf
            newSceneInstance.configuration = configuration
            set($nowScene, newSceneInstance)
        }, 1000)
    },
)

export const $configurationChanged = atom(
    (get) => get($initScene).configuration !== get($nowConfiguration),
)

// export const $initSceneConfiguraion = atom<string>()
// export const $nowSceneConfiguraion = atom<string>()

// export const $scene = atom<SceneInstance>()

export const $testDatabase = atom(
    (get) => {
        return convertDatasourceItemToDatabase(get($nowScene), 'test')
    },
    (get, set, newDatabase: Database) => {
        const scene = get($nowScene)
        if (scene) {
            const newSceneInstance = updateDatabaseToDatasourceItem(newDatabase, scene, 'test')
            if (!newSceneInstance) return
            set($nowScene, newSceneInstance)
            set($nowConfiguration, stringifyConfiguration(newSceneInstance.conf))
        }
    },
)
export const $devDatabase = atom(
    (get) => {
        return convertDatasourceItemToDatabase(get($nowScene), 'dev')
    },
    (get, set, newDatabase: Database) => {
        const scene = get($nowScene)
        if (scene) {
            const newSceneInstance = updateDatabaseToDatasourceItem(newDatabase, scene, 'dev')
            if (!newSceneInstance) return
            set($nowScene, newSceneInstance)
            set($nowConfiguration, stringifyConfiguration(newSceneInstance.conf))
        }
    },
)

function convertDatasourceItemToDatabase(
    sceneInstance: SceneInstance | undefined,
    env: 'test' | 'dev',
): Database {
    const target = {
        ...sceneInstance?.conf?.dataSource?.base,
        ...sceneInstance?.conf?.dataSource?.[env],
    }
    const parse = parseJdbcUrl(target.jdbcUrl || '')
    const result: Database = {
        ...target,
        host: parse.host || '',
        port: parse.port || '',
        catalog: parse.catalog || '',
    }
    if (result.dialect === 'oracle') {
        result.catalog = target.username
    }
    return result
}

function updateDatabaseToDatasourceItem(
    database: Database,
    sceneInstance: SceneInstance,
    env: 'test' | 'dev',
): SceneInstance | null {
    const newSceneInstance = structuredClone(sceneInstance)

    const base = sceneInstance?.conf?.dataSource?.base || ({} as DatasourceItem)

    const target = sceneInstance?.conf?.dataSource?.[env] || ({} as DatasourceItem)

    const keys = ['jdbcUrl', 'driverClassName', 'username', 'schema', 'dialect']
    let trigger = false

    keys.forEach((key: string) => {
        // @ts-ignore
        const val = target[key] || base[key]
        // @ts-ignore
        const newVal = database[key]

        if (newVal != val) {
            // @ts-ignore
            target[key] = newVal
            trigger = true
        }
    })

    if (!trigger) {
        return null
    }

    initPaths(newSceneInstance, ['conf', 'dataSource'])
    // @ts-ignore
    newSceneInstance.conf.dataSource[env] = target
    return newSceneInstance
}

export function resetConfiguration() {
    store.set($nowDebouncedConfiguration, store.get($initScene).configuration)
}

export function saveConfiguration() {
    const configuration = store.get($nowConfiguration)
    // 保存配置
    sceneApis
        .saveScene({
            id: store.get($sceneId),
            configuration: configuration,
        })
        .then((res) => {
            // 保存成功
            store.set($initScene, {
                ...store.get($initScene),
                configuration: configuration,
            })
        })
}
