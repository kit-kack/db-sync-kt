import { atom, type Getter, type Setter } from 'jotai'
import type { ModuleRootTemplate } from '@/pages/modules/type'
import type { DatasourceItem, SceneConfiguration } from '@/utils/scene/configuration-def'
import { parseJdbcUrl } from '@/utils/scene/parseJdbcUrl'
import { YAWN } from 'yawn-yaml'
import { withImmer } from 'jotai-immer'
import type { Table } from '@/utils/scene/database'
import { notifications } from '@mantine/notifications'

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

export const $loadedSceneId = atom<string>('')

export const $nowConfiguration = atom<string>('')
export const $nowYawnYamlInstance = atom<YAWN>({} as YAWN)
export const $nowRuntimeConf = atom<SceneConfiguration>({} as SceneConfiguration)

export const $debouncedRuntimeConf = withImmer(
    atom(
        (get) => {
            return get($nowRuntimeConf)
        },
        (get, set, runtimeConf: SceneConfiguration) => {
            set($nowRuntimeConf, runtimeConf)
            const instance = get($nowYawnYamlInstance)
            instance.json = runtimeConf
            set($nowConfiguration, instance.yaml)
        },
    ),
)
export const $nowDebouncedConfiguration = atom(
    (get) => {
        return get($nowConfiguration)
    },
    (get, set, configuration: string, options?: { immediate?: boolean }) => {
        set($nowConfiguration, configuration)
        const runner = () => {
            let newYawnInstance: YAWN | null = null
            try {
                newYawnInstance = new YAWN(configuration)
            } catch (e) {}
            if (!newYawnInstance) {
                return
            }
            set($nowYawnYamlInstance, newYawnInstance)
            set($nowRuntimeConf, newYawnInstance.json)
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

export const $configurationChanged = atom(
    (get) => get($initScene).configuration !== get($nowConfiguration),
)

// export const $initSceneConfiguraion = atom<string>()
// export const $nowSceneConfiguraion = atom<string>()

// export const $scene = atom<SceneInstance>()

export const $testDatabase = atom(
    (get) => {
        return convertDatasourceItemToDatabase(get($debouncedRuntimeConf), 'test')
    },
    (get, set, newDatabase: Database) => {
        updateDatabaseToConfiguration(get, set, newDatabase, 'test')
    },
)
export const $devDatabase = atom(
    (get) => {
        return convertDatasourceItemToDatabase(get($debouncedRuntimeConf), 'dev')
    },
    (get, set, newDatabase: Database) => {
        updateDatabaseToConfiguration(get, set, newDatabase, 'dev')
    },
)

/**
 * 更新数据库配置 至 整体配置文件
 */
function updateDatabaseToConfiguration(
    get: Getter,
    set: Setter,
    newDatabase: Database,
    env: 'test' | 'dev',
) {
    const scene = get($nowScene)
    if (scene) {
        const runtimeConf = updateDatabaseToDatasourceItem(
            newDatabase,
            get($debouncedRuntimeConf),
            env,
        )
        if (!runtimeConf) return
        const newYawnInstance = get($nowYawnYamlInstance)

        // 原始对象
        const originRuntimeConf = newYawnInstance.json
        const originConfiguration = get($nowConfiguration)
        try {
            newYawnInstance.json = runtimeConf
            const newConfiguration = newYawnInstance.yaml
            set($nowConfiguration, newConfiguration)
        } catch (e) {
            notifications.show({
                color: 'red',
                title: '配置格式非法，无法保存',
                message: '请先修改配置文件，确保其格式正确',
            })

            // 恢复原始对象
            newYawnInstance.json = originRuntimeConf
            set($nowConfiguration, originConfiguration)
            throw e
        }
    }
}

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
        const parse = parseJdbcUrl(target.jdbcUrl)
        target.host = parse.host || ''
        target.port = parse.port || ''
        target.catalog = parse.catalog || ''
    }
    if (target.dialect === 'oracle') {
        target.catalog = target.username
    }

    return target
}

function updateDatabaseToDatasourceItem(
    database: Database,
    runtimeConf: SceneConfiguration,
    env: 'test' | 'dev',
): SceneConfiguration | null {
    let trigger = false

    const newItem = getSafeDatasourceItem({
        ...runtimeConf.dataSource?.base,
        ...runtimeConf.dataSource?.[env],
    })

    datasourceKeys.forEach((key: string) => {
        // @ts-ignore
        const val = newItem[key]
        // @ts-ignore
        const newVal = database[key]

        if (newVal != val) {
            // @ts-ignore
            newItem[key] = newVal
            trigger = true
        }
    })

    if (!trigger) {
        return null
    }

    return {
        ...runtimeConf,
        dataSource: {
            ...runtimeConf.dataSource,
            [env]: newItem,
        },
    }
}

// ===================== database =====================
export const $devAllTables = atom<Table[]>([])
