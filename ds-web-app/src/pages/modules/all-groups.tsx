import type { NonIndexRouteObject } from 'react-router'
import type { LookupConfig, LookupGroup } from './type'
import { sceneClientLoader, ScenePage } from '../scene/route'
import { dictGenClientLoader, DictGenPage } from './dict/route'
import { DEFAULT_DICT_GEN_PROMPT, DICT_GEN_PROMPT_DESC } from './dict/prompt'

interface InternalLookupGroupParams<T extends string> extends NonIndexRouteObject {
    lookups?: Record<T, Omit<LookupConfig, 'lookup'>>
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
        lookups: {
            META_YML: {
                language: 'yaml',
                desc: '元配置',
                configDesc:
                    '通用同步的 YAML 元配置，作用于场景内所有同步任务及生成的 SQL 文件。file-limit 控制文件数量：格式为「每天数量 最大保留天数 总数」，填 - 表示不限制；file-start-content 自定义生成文件开头注释，支持 ${username}、${ip}、${now} 变量。',
            },
        },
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
                configDesc:
                    '用于「刷新本地字典缓存」的 SQL 查询，为页面提供字典分组与码值数据（结果本地缓存 30 分钟）。需返回 gcode（字典组编码）、gname（字典组名称）、code（码值）、text（文本）、sort（排序）列，id 可选；表名支持 [[tableName]] 写法，工具会按当前环境的 schema 自动补全。',
            },
            GEN_SQL: {
                language: 'kotlin',
                desc: '生成字典SQL',
                configDesc:
                    '点击字典生成页「生成」时执行的 Kotlin 脚本，用于自定义生成字典 SQL 的逻辑。可通过 context.attrs["data"] 获取当前字典组（code、name、children），children 中每项包含 code、text、sort、id；可使用 context.advancedAction 的 runUseTable 等能力输出 SQL，脚本生成的 SQL 会直接展示。',
            },
            AI_PROMPT: {
                language: 'markdown',
                desc: 'AI生成码值提示词',
                configDesc: DICT_GEN_PROMPT_DESC,
                code: DEFAULT_DICT_GEN_PROMPT,
            },
        },
    },
})
