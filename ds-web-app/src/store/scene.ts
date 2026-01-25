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
    // runtime property
    // runningSessionKey: RunningSessionKey
    // status: DbSyncStatus | null
    // moduleList?: ModuleRootTemplate[]
}
