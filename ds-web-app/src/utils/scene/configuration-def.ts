// yaml列表项一般为 'xxx' 为  { 'xxx': T }格式
export type YamlListItem<T> = string | Record<string, T>

export type YamlSubConfig = Array<YamlListItem<{ search?: Array<YamlListItem<string>> }>>

export interface DatasourceItem {
    jdbcUrl?: string
    driverClassName?: string
    username?: string
    password?: string
    schema?: string
    dialect?: string
}

export interface DataSource {
    base?: DatasourceItem
    dev?: DatasourceItem
    test?: DatasourceItem
}

export interface Generate {
    'include-schema'?: boolean
    'sql-output-style'?: 'lowercase' | 'uppercase'
    'update-statement'?: 'update' | 'insert' | 'update-full'
    'diff-ignore-columns'?: string[]
    'table-data-sync'?: 'diff' | 'full'
    'sql-file-split'?: boolean
    'structure-auto-check'?: boolean
    'column-name-ignore-case'?: boolean
    /** 结构对比项，多个用英文逗号拼接：basic / index / foreignIndex / function / procedure / trigger / view / sequence；未配置为前三项 */
    'structure-diff-items'?: string
    /** 是否生成整对象删除语句（视图 / 函数 / 存储过程 / 触发器 / 序列 的 DROP），默认 false */
    'structure-diff-drop'?: boolean
}

export type TypeMappingDialect =
    | 'mysql'
    | 'oracle'
    | 'postgresql'
    | 'kingbase'
    | 'oceanbase'
    | 'oceanbase_oracle'
    | 'sqlserver'

/**
 * 顶层 type-mapping 配置：源方言 -> 目标方言 -> 源类型 -> 目标类型模板
 */
export type TypeMappingConfig = Partial<
    Record<TypeMappingDialect, Partial<Record<TypeMappingDialect, Record<string, string>>>>
>

export interface DynamicTableItem {
    tableName: string
    data?: boolean
    structure?: boolean
    disabled?: boolean
    group?: string
    conf?: object
    notInDb?: boolean
}

export type TableItemPlain = string
export type TableItemRecord = Record<string, { rules?: YamlListItem<any>[] }>

export type TableItem = TableItemPlain | TableItemRecord
export type Action = TableItem[]

export function convertTableItemToPair(
    item: TableItem,
): [string, TableItemRecord[keyof TableItemRecord] | null] {
    if (!item) return ['', null]
    if (typeof item === 'string') {
        return [item, null]
    }
    // 获取唯一的key
    console.log('table-item', item)
    const key = Object.keys(item)[0]
    return [key, item[key]]
}

export interface SceneConfiguration {
    /**
     * 数据源配置
     */
    dataSource: DataSource
    /**
     * 生成配置
     */
    generate?: Generate
    /**
     * 跨方言字段类型映射覆盖配置
     */
    'type-mapping'?: TypeMappingConfig
    /**
     * 数据配置
     */
    data?: Action
    /**
     * 结构配置
     */
    structure?: Action
    /**
     * 配置配置
     */
    conf?: Action
    /**
     * 动态表配置
     */
    dynamic?: Record<string, DynamicTableItem>
}
