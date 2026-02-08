import { atom } from 'jotai'
import type { ModuleRootTemplate } from './module-template'
import type { DatasourceItem, SceneConfiguration } from '@/utils/scene/configuration-def'
import { parseJdbcUrl } from '@/utils/scene/parseJdbcUrl'
import { initPaths } from '@/utils/paths'
import { store } from '.'
import { sceneApis } from '@/api/scene'
import { YAWN } from 'yawn-yaml'
import { withImmer } from 'jotai-immer'
import type { Table } from '@/utils/scene/database'
import { modals } from '@mantine/modals'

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
            // set($nowScene, { ...get($nowScene), configuration: configuration })
            const newYawnInstance = new YAWN(configuration)
            set($nowYawnYamlInstance, newYawnInstance)
            set($nowRuntimeConf, newYawnInstance.json)
        }
        if (options?.immediate) {
            runner()
        } else {
            // 清除上一次的定时器
            clearTimeout(($nowDebouncedConfiguration as any)._timer)
            // 设置新的定时器
            ;($nowDebouncedConfiguration as any)._timer = setTimeout(runner, 1000)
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
        const scene = get($nowScene)
        if (scene) {
            const runtimeConf = updateDatabaseToDatasourceItem(
                newDatabase,
                get($debouncedRuntimeConf),
                'test',
            )
            if (!runtimeConf) return
            const newYawnInstance = get($nowYawnYamlInstance)
            newYawnInstance.json = runtimeConf
            const newConfiguration = newYawnInstance.yaml
            // set($nowScene, { ...scene, configuration: newConfiguration })
            set($nowConfiguration, newConfiguration)
        }
    },
)
export const $devDatabase = atom(
    (get) => {
        return convertDatasourceItemToDatabase(get($debouncedRuntimeConf), 'dev')
    },
    (get, set, newDatabase: Database) => {
        const scene = get($nowScene)
        if (scene) {
            const runtimeConf = updateDatabaseToDatasourceItem(
                newDatabase,
                get($debouncedRuntimeConf),
                'dev',
            )
            if (!runtimeConf) return
            const newYawnInstance = get($nowYawnYamlInstance)
            newYawnInstance.json = runtimeConf
            const newConfiguration = newYawnInstance.yaml
            // set($nowScene, { ...scene, configuration: newConfiguration })
            set($nowConfiguration, newConfiguration)
        }
    },
)

function convertDatasourceItemToDatabase(
    runtimeConf: SceneConfiguration,
    env: 'test' | 'dev',
): Database {
    const target = {
        ...runtimeConf?.dataSource?.base,
        ...runtimeConf?.dataSource?.[env],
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
    runtimeConf: SceneConfiguration,
    env: 'test' | 'dev',
): SceneConfiguration | null {
    const base = runtimeConf.dataSource?.base || ({} as DatasourceItem)

    const target = runtimeConf.dataSource?.[env] || ({} as DatasourceItem)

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

    initPaths(runtimeConf, ['dataSource'])
    // @ts-ignore
    runtimeConf.dataSource[env] = target
    return runtimeConf
}

export function resetConfiguration() {
    store.set($nowDebouncedConfiguration, store.get($initScene).configuration)
}

export function saveConfiguration() {
    const saveAction = () => {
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

    // 判断是否存在密码配置
    const runtimeConf = store.get($debouncedRuntimeConf)
    const devPassword =
        runtimeConf?.dataSource?.dev?.password || runtimeConf?.dataSource?.base?.password
    const testPassword =
        runtimeConf?.dataSource?.test?.password || runtimeConf?.dataSource?.base?.password
    const hasPassword = devPassword != null || testPassword != null
    if (hasPassword) {
        modals.openConfirmModal({
            title: '密码操作',
            children: (
                <>
                    配置中存在本地密码信息，保存前请进行下面操作
                    {devPassword && <div>dev密码: {devPassword}</div>}
                    {testPassword && <div>test密码: {testPassword}</div>}
                </>
            ),
            labels: { confirm: '覆盖远程密码', cancel: '丢弃本地密码' },
            onCancel: () => {
                store.set($debouncedRuntimeConf, (draft) => {
                    if (draft.dataSource?.dev?.password) delete draft.dataSource.dev.password
                    if (draft.dataSource?.test?.password) delete draft.dataSource.test.password
                    if (draft.dataSource?.base?.password) delete draft.dataSource.base.password
                })
                if (store.get($configurationChanged)) {
                    saveAction()
                }
            },
            onConfirm: async () => {
                if (devPassword) {
                    await sceneApis.changeScenePwd({
                        sceneId: store.get($sceneId),
                        env: 'DEV',
                        pwd: devPassword,
                    })
                }
                if (testPassword) {
                    await sceneApis.changeScenePwd({
                        sceneId: store.get($sceneId),
                        env: 'TEST',
                        pwd: testPassword,
                    })
                }
                store.set($debouncedRuntimeConf, (draft) => {
                    if (draft.dataSource?.dev?.password) delete draft.dataSource.dev.password
                    if (draft.dataSource?.test?.password) delete draft.dataSource.test.password
                    if (draft.dataSource?.base?.password) delete draft.dataSource.base.password
                })
                if (store.get($configurationChanged)) {
                    saveAction()
                }
            },
            onClose: () => {},
        })
    } else {
        saveAction()
    }
}

// ===================== database =====================
export const $devAllTables = atom<Table[]>([])
