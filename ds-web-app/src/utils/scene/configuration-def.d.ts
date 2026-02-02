// yaml列表项一般为 'xxx' 为  { 'xxx': T }格式
type YamlListItem<T> = string | Record<string, T>

type YamlSubConfig = Array<YamlListItem<{ search?: Array<YamlListItem<string>> }>>

interface DatasourceItem {
    jdbcUrl?: string
    driverClassName?: string
    username?: string
    password?: string
    schema?: string
    dialect?: string
}

interface DataSource {
    base?: DatasourceItem
    dev?: DatasourceItem
    test?: DatasourceItem
}

interface Generate {
    'include-schema'?: boolean
    'sql-output-style'?: 'lowercase' | 'uppercase'
    'update-statement'?: 'update' | 'insert'
    'diff-ignore-columns'?: string[]
    'table-data-sync'?: 'diff' | 'full'
    'sql-file-split'?: boolean
    'retain-old-file-count'?: number
}

type TableItem =
    | string
    | Record<
          string,
          {
              rules?: YamlListItem<any>[]
          }
      >
type Action = TableItem[]

export interface SceneConfiguration {
    /**
     * 数据源配置
     */
    dataSource?: DataSource
    /**
     * 生成配置
     */
    generate?: Generate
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
}
