import { atom } from 'jotai'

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
    // moduleList?: ModuleRootTemplate[]
}

export interface Database {
    host: string
    port: string
    user: string
    password?: string
    dialect: string
    schema?: string
    catalog?: string
    jdbcUrl?: string
    driverClassName?: string
}

export interface TableItem {
    tableName: string
    supportData: boolean
    supportStructure: boolean
    rules: any
}

export interface SceneConfiguration {
    test: Database
    dev: Database
    tables: TableItem[]
}

export const $scene = atom<SceneInstance>()

export const $testDatabase = atom(
    (get) => {
        const scene = get($scene)
        return scene?.conf?.test || ({} as Database)
    },
    (get, set, newDatabase: Database) => {
        const scene = get($scene)
        if (scene) {
            const updatedScene = {
                ...scene,
                conf: {
                    ...scene.conf,
                    test: newDatabase,
                },
            }
            set($scene, updatedScene)
        }
    },
)
export const $devDatabase = atom(
    (get) => {
        const scene = get($scene)
        return scene?.conf?.dev || ({} as Database)
    },
    (get, set, newDatabase: Database) => {
        const scene = get($scene)
        if (scene) {
            const updatedScene = {
                ...scene,
                conf: {
                    ...scene.conf,
                    dev: newDatabase,
                },
            }
            set($scene, updatedScene)
        }
    },
)
