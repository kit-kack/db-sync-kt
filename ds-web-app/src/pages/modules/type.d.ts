export interface LookupConfig {
    lookup: string
    language: string
    desc: string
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
