export interface LookupConfig {
    lookup: string
    language: string
    desc: string
    /** 模块配置界面底部展示的说明文字（仅展示，不参与保存） */
    configDesc?: string
    // internal property
    code?: string
}

export interface LookupGroup<T extends string> {
    group: string
    route: string
    lookups: Record<T, LookupConfig>
}

export interface ModuleRootTemplate {
    domain: string
    name: string
    desc: string
    profile?: string
    logicProfileList?: string[] | null
    disabled?: boolean
    enabled?: boolean
}
