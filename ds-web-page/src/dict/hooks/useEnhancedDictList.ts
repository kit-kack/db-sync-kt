import { computed, ref, toRaw } from 'vue'
import type { DictGroup, DictItem, EnhancedDictItem } from '../type'
import type { DragSortContext } from 'tdesign-vue-next'

const EMPTY: DictGroup = { dictName: '', dictCode: '', dictList: [] }

export function useEnhancedDictList() {
    const originDictObj = ref<DictGroup>(EMPTY)

    const originDictMap = computed<Record<string, DictItem>>(() => {
        return originDictObj.value.dictList.reduce((prev, cur) => {
            prev[cur.id] = cur
            return prev
        }, {})
    })

    const nowDictObj = ref<DictGroup>(structuredClone(EMPTY))

    const enhancedDictList = computed<EnhancedDictItem[]>(() => {
        const dictList = nowDictObj.value.dictList
        return dictList.map((item) => {
            const origin = originDictMap.value[item.id]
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
    })

    const hasDictListChanged = computed(() => {
        const list = enhancedDictList.value
        return list.some((item) => {
            return item.state.text || item.state.code || item.state.sort
        })
    })

    const hasDictGroupChanged = computed(() => {
        return (
            nowDictObj.value.dictName !== originDictObj.value.dictName ||
            nowDictObj.value.dictCode !== originDictObj.value.dictCode
        )
    })

    function switchDictGroupData(DictData: DictGroup) {
        originDictObj.value = DictData
        nowDictObj.value = structuredClone(DictData)
    }

    function resetAll() {
        nowDictObj.value = structuredClone(toRaw(originDictObj.value))
    }

    function modifyRowValue<T extends keyof DictItem>(
        index: number,
        colKey: T,
        value: DictItem[T],
    ) {
        nowDictObj.value.dictList[index]![colKey] = value
    }

    function resetRowValue<T extends keyof DictItem>(index: number, colKey: T, origin: DictItem) {
        const item = nowDictObj.value.dictList[index]!
        item[colKey] = origin[colKey]!
    }

    function deleteRow(index: number) {
        nowDictObj.value.dictList.splice(index, 1)
    }

    function handleTableDataChange({ currentIndex, targetIndex }: DragSortContext<DictItem>) {
        const list = nowDictObj.value.dictList!
        const current = list[currentIndex]!
        const target = list[targetIndex]!
        // 交换排序号
        const currentSort = current.sort
        current.sort = target.sort
        target.sort = currentSort
        // 交换位置
        list[currentIndex] = target
        list[targetIndex] = current
    }

    return {
        nowDictObj,
        enhancedDictList,
        switchDictGroupData,
        modifyRowValue,
        resetRowValue,
        resetAll,
        deleteRow,
        handleTableDataChange,
        hasDictListChanged,
        hasDictGroupChanged,
    }
}
