import type { NonIndexRouteObject } from 'react-router'
import type { LookupConfig, LookupGroup } from './type'
import { sceneClientLoader, ScenePage } from '../scene/route'
import { dictGenClientLoader, DictGenPage } from './dict/route'
import { SyncReadMe } from './_readme/sync'
import { DictReadMe } from './_readme/dict'

interface InternalLookupGroupParams<T extends string> extends NonIndexRouteObject {
    lookups?: Record<T, Omit<LookupConfig, 'lookup'>>
    readMe?: () => React.ReactNode
}

export type InternalLookupGroup<T extends string> = LookupGroup<T> &
    NonIndexRouteObject & { readMe?: () => React.ReactNode }

type Convert<T> =
    T extends Record<any, any>
        ? {
              [K in keyof T]: T[K] extends InternalLookupGroupParams<infer Z>
                  ? InternalLookupGroup<Z>
                  : never
          }
        : never

function initAllGroup<T extends Record<string, InternalLookupGroupParams<any>>>(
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

export const ALL_GROUPS = initAllGroup({
    // 通用数据库同步
    GENERAL_SYNC: {
        path: 'sync',
        loader: sceneClientLoader,
        Component: ScenePage,
        readMe: () => <SyncReadMe />,
    },
    // 字典生成
    DICT_GEN: {
        path: 'dict',
        loader: dictGenClientLoader,
        Component: DictGenPage,
        lookups: {
            FETCH_DATA: {
                language: 'sql',
                desc: '拉取字典数据',
            },
            GEN_SQL: {
                language: 'kotlin',
                desc: '生成字典SQL',
            },
        },
        readMe: () => <DictReadMe />,
    },
})
