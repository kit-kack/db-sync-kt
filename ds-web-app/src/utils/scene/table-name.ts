import type { DynamicTableItem } from './configuration-def'

export type DynamicTableMap = Record<string, DynamicTableItem>

/**
 * 动态表配置以表名（统一小写）为 key。这里按忽略大小写的方式查找已存在的配置 key：
 * 找到时返回已存在的 key，避免为同一张表写入重复条目；未找到时返回小写表名。
 */
export function resolveDynamicTableKey(
    dynamicMap: DynamicTableMap | undefined,
    tableName: string,
): string {
    const lower = tableName.toLowerCase()
    if (!dynamicMap) return lower
    if (Object.prototype.hasOwnProperty.call(dynamicMap, lower)) return lower
    return Object.keys(dynamicMap).find((key) => key.toLowerCase() === lower) ?? lower
}

/**
 * 按忽略大小写查找表在动态配置中的条目。
 */
export function findDynamicTableItem(
    dynamicMap: DynamicTableMap | undefined,
    tableName: string,
): DynamicTableItem | undefined {
    if (!dynamicMap) return undefined
    const lower = tableName.toLowerCase()
    if (Object.prototype.hasOwnProperty.call(dynamicMap, lower)) return dynamicMap[lower]
    const key = Object.keys(dynamicMap).find((name) => name.toLowerCase() === lower)
    return key === undefined ? undefined : dynamicMap[key]
}

/**
 * 按忽略大小写移除表在动态配置中的所有条目。
 */
export function removeDynamicTableItem(
    dynamicMap: DynamicTableMap | undefined,
    tableName: string,
): DynamicTableMap {
    const lower = tableName.toLowerCase()
    const result: DynamicTableMap = {}
    for (const [key, value] of Object.entries(dynamicMap || {})) {
        if (key.toLowerCase() !== lower) result[key] = value
    }
    return result
}
