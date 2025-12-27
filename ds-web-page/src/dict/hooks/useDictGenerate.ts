import { ref, type Ref } from 'vue'
import type { DictItemGenerateRule } from '../type'
import type { LocalDictGroup, LocalDictItem } from './useGetDictData'

export function useDictGenerateRule(dictGroupRef: Ref<LocalDictGroup>) {
    const rule = ref<DictItemGenerateRule>({
        sort: {
            increment: 1,
        },
        code: {
            strategy: 'none',
            incrementStragety: {
                increment: 1,
            },
        },
    })
    let count = 0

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
            dictList.length > 1 && lastIndex > 0 ? dictList[lastIndex - 1]!.sort : void 0
        if (lastTwoSort !== void 0) {
            if (lastSort > lastTwoSort) {
                return lastSort + (lastSort - lastTwoSort)
            }
        }
        return lastSort + rule.value.sort.increment
    }

    function addNewRow(row?: Partial<LocalDictItem> | null, rowIndex?: number): LocalDictItem {
        const id = Date.now() + '-' + count++
        const newSort = generateSort(dictGroupRef.value.children, rowIndex)

        const newRow: LocalDictItem = {
            id: id,
            text: row?.text || '',
            code: row?.code || '',
            sort: newSort,
        }
        if (rowIndex !== undefined) {
            dictGroupRef.value.children.splice(rowIndex, 0, newRow)
            return newRow
        }

        dictGroupRef.value.children.push(newRow)
        return newRow
    }

    function addNewRowList(list: Partial<LocalDictItem>[]) {
        list.forEach((item) => addNewRow(item))
    }

    return {
        rule,
        addNewRow,
        addNewRowList,
    }
}
