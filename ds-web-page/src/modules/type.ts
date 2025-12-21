import { type AsyncComponentLoader } from 'vue'

export interface LookupConfig {
    lookup: string
    language: string
    desc: string
}

export interface LookupGroup<T extends string> {
    group: string
    component: AsyncComponentLoader
    lookups: Record<T, LookupConfig>
}

interface InternalLookupGroup<T extends string> {
    component: AsyncComponentLoader
    lookups?: Record<T, Omit<LookupConfig, 'lookup'>>
}

export interface ModuleRootTemplate {
    domain: string
    name: string
    desc: string
    profile?: string
    logicProfileList?: string[] | null
    enabled?: boolean
}

type Convert<T> =
    T extends Record<any, any>
        ? {
              [K in keyof T]: LookupGroup<T[K] extends InternalLookupGroup<infer Z> ? Z : never>
          }
        : never

export function initAllGroup<T extends Record<string, InternalLookupGroup<any>>>(
    allGroup: T,
): Convert<typeof allGroup> {
    const finalAllGroup = {} as Convert<typeof allGroup>
    Object.keys(allGroup).forEach((key) => {
        const group = allGroup[key]!
        const lookups = { ...group.lookups }
        Object.keys(lookups).forEach((lookup) => {
            // @ts-expect-error - lookup is a valid key
            lookups[lookup] = { ...lookups[lookup], lookup }
        })
        // @ts-expect-error - group is a valid key
        finalAllGroup[key] = { ...group, lookups, group: key }
    })
    return finalAllGroup
}
