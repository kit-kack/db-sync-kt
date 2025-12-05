export interface DictItem{
    id: string
    name: string
    code: string
    sort: number
}

export interface EnhancedDictItem extends DictItem{
    origin?: DictItem
    state: Record<keyof DictItem, "success" | "warning" | null>
}



export interface DictGroup<T extends DictItem = DictItem>{
    dictName: string
    dictCode: string
    dictList: T[]
}