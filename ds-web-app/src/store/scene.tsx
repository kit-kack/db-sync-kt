import {atom} from 'jotai'
import type {ModuleRootTemplate} from '@/pages/modules/type'
import type {DatasourceItem, SceneConfiguration} from '@/utils/scene/configuration-def'
import YAML from 'yaml'
import {parseJdbcUrl} from '@/utils/scene/parseJdbcUrl'
import {$isAdminMode} from '@/store/user'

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
    now?: number
    /**
     * 当前用户对该场景是否拥有编辑保存权限（后端按角色 + 授权记录计算）
     */
    canEdit?: boolean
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

export const enum SceneMode {
    CODE = 'code',
    WORKBENCH = 'workbench',
}

export const $nowScene = atom<SceneInstance>({} as SceneInstance)
export const $sceneId = atom((get) => get($nowScene).id)

/**
 * 当前用户是否拥有当前场景的编辑保存权限
 *
 * 管理员与超级管理员对全部场景拥有编辑保存权限；其他用户在分享邀请时被授予 canEdit 才会放开。
 */
export const $canEditScene = atom((get) => {
    if (get($isAdminMode)) {
        return true
    }
    return Boolean(get($nowScene).canEdit)
})

export const $loadedSceneId = atom<string>('')
export const $sceneMode = atom<SceneMode>(SceneMode.WORKBENCH)

export const $originRuntimeConf = atom<SceneConfiguration>({} as SceneConfiguration)
export const $nowRuntimeConf = atom<SceneConfiguration>({} as SceneConfiguration)

export const $originConfiguration = atom<string>('')
export const $nowConfiguration = atom<string>('')
export const $nowDebouncedConfiguration = atom(
    (get) => {
        return get($nowConfiguration)
    },
    (get, set, configuration: string, options?: { immediate?: boolean }) => {
        set($nowConfiguration, configuration)
        if (get($sceneMode) !== SceneMode.CODE) {
            return
        }
        const runner = () => {
            try {
                if (get($sceneMode) !== SceneMode.CODE) {
                    return
                }
                const obj = YAML.parse(configuration) as SceneConfiguration
                if (obj) {
                    set($devDatabase, convertDatasourceItemToDatabase(obj, 'dev'))
                    set($testDatabase, convertDatasourceItemToDatabase(obj, 'test'))
                }
            } catch (e) {}
        }
        if (options?.immediate) {
            runner()
        } else {
            // 清除上一次的定时器
            clearTimeout(($nowDebouncedConfiguration as any)._timer)
            // 设置新的定时器
            ;($nowDebouncedConfiguration as any)._timer = setTimeout(runner, 2000)
        }
    },
)

function deepEqual(a: unknown, b: unknown): boolean {
    if (a === b) return true
    if (a == null || b == null) return false
    if (typeof a !== typeof b) return false
    if (typeof a !== 'object') return false

    const aObj = a as Record<string, unknown>
    const bObj = b as Record<string, unknown>
    const aKeys = Object.keys(aObj)
    const bKeys = Object.keys(bObj)

    if (aKeys.length !== bKeys.length) return false

    for (const key of aKeys) {
        if (!bKeys.includes(key)) return false
        if (!deepEqual(aObj[key], bObj[key])) return false
    }

    return true
}

export const $configurationChanged = atom((get) => {
    if (get($sceneMode) !== SceneMode.CODE)
        return !deepEqual(get($originRuntimeConf), get($nowRuntimeConf))
    else return get($nowConfiguration) !== get($originConfiguration)
})

export const $testDatabase = atom<Database>({} as Database)
export const $devDatabase = atom<Database>({} as Database)

const datasourceKeys: (keyof DatasourceItem)[] = [
    'jdbcUrl',
    'driverClassName',
    'username',
    'schema',
    'dialect',
]

/**
 * 获取安全的DatasourceItem，避免后续序列化失败
 */
function getSafeDatasourceItem(obj: object & any) {
    const result = {} as DatasourceItem
    for (const dataKey of datasourceKeys) {
        const val = obj[dataKey]
        if (val !== null && val !== void 0) {
            if (typeof val === 'string' || typeof val === 'number') {
                result[dataKey] = val.toString()
            }
        }
    }
    return result
}

function convertDatasourceItemToDatabase(
    runtimeConf: SceneConfiguration,
    env: 'test' | 'dev',
): Database {
    const target = getSafeDatasourceItem({
        ...runtimeConf?.dataSource?.base,
        ...runtimeConf?.dataSource?.[env],
    }) as Database
    if (target.jdbcUrl) {
        const parse = parseJdbcUrl(target)
        target.host = parse.host || ''
        target.port = parse.port || ''
        target.catalog = parse.catalog || ''
    }
    if (target.dialect === 'oracle' || target.dialect === 'oceanbase_oracle') {
        target.catalog = target.username
    }

    return target
}
