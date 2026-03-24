import { useMemo } from 'react'
import type { LocalDictGroup, LocalDictItem } from './useGetDictData'
import { useImmer } from 'use-immer'
import { isEmpty } from 'lodash-es'

export interface EnhancedDictItem extends LocalDictItem {
    origin?: LocalDictItem
    state: Record<keyof LocalDictItem, 'success' | 'warning' | null>
}

type DictCodeStrategy = 'increment' | 'pinyin' | 'english' | 'none'

export interface DictItemGenerateRule {
    sort: {
        /**
         * 递增量
         */
        increment: number
    }
    code: {
        /**
         * 生成策略
         */
        strategy: DictCodeStrategy

        incrementStragety: {
            /**
             * 递增量
             */
            increment: number
            /**
             * 保留几位
             */
            size?: number
        }
    }
}

const defaultRule: DictItemGenerateRule = {
    sort: {
        increment: 1,
    },
    code: {
        strategy: 'none',
        incrementStragety: {
            increment: 1,
        },
    },
}

function generateSort(dictList: LocalDictItem[], rowIndex?: number): number {
    if (dictList.length <= 0) {
        return 1
    }
    if (rowIndex !== void 0 && rowIndex <= 0) {
        return 1
    }
    const lastIndex = rowIndex !== void 0 ? rowIndex - 1 : dictList.length - 1

    // 如果指定了排序增量
    const lastSort: number = dictList[lastIndex]!.sort
    const lastTwoSort: number | undefined =
        dictList.length > 1 && lastIndex > 0 ? dictList[lastIndex - 1]?.sort || void 0 : void 0
    if (lastTwoSort !== void 0) {
        if (lastSort > lastTwoSort) {
            return lastSort + (lastSort - lastTwoSort)
        }
    }
    return lastSort + defaultRule.sort.increment
}

const EMPTY: LocalDictGroup = {
    name: '',
    code: '',
    children: [{ id: '0', text: '', code: '', sort: 1 }],
}

export function useEnhancedDictList() {
    const [originDictObj, setOriginDictObj] = useImmer<LocalDictGroup>(structuredClone(EMPTY))

    const originDictMap = useMemo(() => {
        return originDictObj.children.reduce(
            (prev, cur) => {
                prev[cur.id] = cur
                return prev
            },
            {} as Record<string, LocalDictItem>,
        )
    }, [originDictObj.children])

    const [nowDictGroup, setNowDictGroup] = useImmer<LocalDictGroup>(structuredClone(EMPTY))

    const enhancedDictList = useMemo(() => {
        const dictList = nowDictGroup.children || []
        return dictList.map((item) => {
            const origin = originDictMap[item.id]
            return {
                ...item,
                origin,
                state: {
                    text: origin ? (origin.text === item.text ? null : 'warning') : 'success',
                    code: origin ? (origin.code === item.code ? null : 'warning') : 'success',
                    sort: origin ? (origin.sort === item.sort ? null : 'warning') : 'success',
                },
            }
        }) as EnhancedDictItem[]
    }, [nowDictGroup.children, originDictMap])

    const hasDictListChanged = useMemo(() => {
        return enhancedDictList.some((item) => {
            return item.state.text || item.state.code || item.state.sort
        })
    }, [enhancedDictList])

    const hasDictGroupChanged = useMemo(() => {
        return nowDictGroup.name !== originDictObj.name || nowDictGroup.code !== originDictObj.code
    }, [nowDictGroup, originDictObj])

    function switchDictGroupData(groupData: LocalDictGroup) {
        setOriginDictObj(structuredClone(groupData))
        setNowDictGroup(structuredClone(groupData))
    }

    function resetAll() {
        switchDictGroupData(EMPTY)
    }

    function modifyRowValue<T extends keyof LocalDictItem>(
        index: number,
        colKey: T,
        value: LocalDictItem[T],
    ) {
        setNowDictGroup((draft) => {
            draft.children[index]![colKey] = value
        })
    }

    function resetRowValue<T extends keyof LocalDictItem>(
        index: number,
        colKey: T,
        origin: LocalDictItem,
    ) {
        setNowDictGroup((draft) => {
            draft.children[index]![colKey] = origin[colKey]!
        })
    }

    function deleteRow(index: number) {
        setNowDictGroup((draft) => {
            draft.children.splice(index, 1)
        })
    }

    function addNewRow(row: Partial<LocalDictItem> | null, rowIndex: number): LocalDictItem {
        const id = Date.now() + '-' + rowIndex
        const newSort = generateSort(nowDictGroup.children, rowIndex)

        const newRow: LocalDictItem = {
            id: id,
            text: row?.text || '',
            code: row?.code || '',
            sort: newSort,
        }
        if (rowIndex !== undefined) {
            setNowDictGroup((draft) => {
                draft.children.splice(rowIndex, 0, newRow)
            })
            return newRow
        }
        setNowDictGroup((draft) => {
            draft.children.push(newRow)
        })
        return newRow
    }

    function addNewRowList(list: Partial<LocalDictItem>[]) {
        setNowDictGroup((draft) => {
            // 从后往前删除空数据
            const nowList = draft.children
            let spliceIndex = -1
            for (let i = nowList.length - 1; i >= 0; i--) {
                const item = nowList[i]
                if (isEmpty(item.text) && isEmpty(item.code)) {
                    spliceIndex = i
                } else {
                    break
                }
            }
            if (spliceIndex !== -1) {
                nowList.splice(spliceIndex, nowList.length - spliceIndex)
            }

            list.forEach((row, index) => {
                const id = Date.now() + '-' + index
                const newSort = generateSort(nowList)

                const newRow: LocalDictItem = {
                    id: id,
                    text: row?.text || '',
                    code: row?.code || '',
                    sort: newSort,
                }
                nowList.push(newRow)
            })
        })
    }

    /**
     * 重新排序
     * @param step 步长，默认为1
     * @param start 起始值，默认为1
     */
    function genSortAsc(step: number = 1, start: number = 1) {
        console.log('genSortAsc', step, start)
        setNowDictGroup((draft) => {
            draft.children.forEach((item, index) => {
                item.sort = start + index * step
            })
        })
    }

    /**
     * 生成顺序码值
     */
    function genNumCodeAsc() {
        const size = Math.max(nowDictGroup.children.length / 10, 2)
        setNowDictGroup((draft) => {
            draft.children.forEach((item, index) => {
                item.code = (index + 1).toString().padStart(size, '0')
            })
        })
    }

    function handleTableDataDragSwap(currentIndex: number, targetIndex: number) {
        setNowDictGroup((draft) => {
            const list = draft.children!
            const current = list[currentIndex]!
            const target = list[targetIndex]!
            console.log('current', current, 'target', target)
            // 交换排序号
            const currentSort = current.sort
            current.sort = target.sort
            target.sort = currentSort
            // 交换位置
            list[currentIndex] = target
            list[targetIndex] = current
        })
    }

    return {
        nowDictGroup,
        enhancedDictList,
        switchDictGroupData,
        modifyRowValue,
        resetRowValue,
        resetAll,
        deleteRow,
        hasDictListChanged,
        hasDictGroupChanged,
        handleTableDataDragSwap,
        addNewRow,
        addNewRowList,
        genSortAsc,
        genNumCodeAsc,
        setNowDictGroup,
    }
}
