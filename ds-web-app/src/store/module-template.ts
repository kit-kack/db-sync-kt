export interface ModuleRootTemplate {
    domain: string
    name: string
    desc: string
    profile?: string
    logicProfileList?: string[] | null
    disabled?: boolean
    enabled?: boolean
}
