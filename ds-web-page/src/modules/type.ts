export interface ModuleConfigBase {
    key: string
    language: string
    desc: string
}

export interface ModuleConfig extends ModuleConfigBase {
    code?: string
}

export interface ModuleRootTemplate extends ModuleConfigBase {
    logicProfileList: string[] | null
}
