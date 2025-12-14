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

    function generateSort(dictList: LocalDictItem[]): number {
        if (dictList.length <= 0) {
            return 1
        }
        // 如果指定了排序增量
        const lastSort: number = dictList[dictList.length - 1]!.sort
        const lastTwoSort: number | undefined =
            dictList.length > 1 ? dictList[dictList.length - 2]!.sort : void 0
        if (lastTwoSort !== void 0) {
            if (lastSort > lastTwoSort) {
                return lastSort + (lastSort - lastTwoSort)
            }
        }
        return lastSort + rule.value.sort.increment
    }

    function addNewRow(row?: Partial<LocalDictItem>): LocalDictItem {
        const id = Date.now() + '-' + count++
        const newSort = generateSort(dictGroupRef.value.children)

        const newRow: LocalDictItem = {
            id: id,
            text: row?.text || '',
            code: row?.code || '',
            sort: newSort,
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
