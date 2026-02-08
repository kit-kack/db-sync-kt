export interface TableColumnType{
    /**
     * 类型名称
     */
    name: string
    /**
     * 大小
     */
    columnSize: number
    /**
     * 小数位数
     */
    scale: number
    /**
     * 字符长度
     */
    charOctetLength: number
}

export interface TableColumn{
    /**
     * 列名
     */
    columnName: string
    /**
     * 列类型
     */
    columnType: TableColumnType
    
    /**
     * 是否非空
     */
    nonNull: boolean

    /**
     * 默认值
     */
    defaultEl?: string

    /**
     * 备注
     */
    remarks?: string
}


export interface Table{
    /**
     * 表名
     */
    tableName: string
    /**
     * 表备注
     */
    tableComment?: string

    /**
     * 字段列表
     */
    columnList: TableColumn[]


    /**
     * 主键列表
     */
    primaryKeys: string[]
    
}