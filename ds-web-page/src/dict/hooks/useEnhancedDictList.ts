import { computed, ref, toRaw } from 'vue'
import type { EnhancedDictItem } from '../type'
import type { DragSortContext } from 'tdesign-vue-next'
import type { LocalDictGroup, LocalDictItem } from './useGetDictData'

const EMPTY: LocalDictGroup = { name: '', code: '', children: [] }

export function useEnhancedDictList() {
    const originDictObj = ref<LocalDictGroup>(EMPTY)

    const originDictMap = computed<Record<string, LocalDictItem>>(() => {
        return originDictObj.value.children.reduce((prev, cur) => {
            prev[cur.id] = cur
            return prev
        }, {})
    })

    const nowDictGroup = ref<LocalDictGroup>(structuredClone(EMPTY))

    const enhancedDictList = computed<EnhancedDictItem[]>(() => {
        const dictList = nowDictGroup.value.children || []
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
            nowDictGroup.value.name !== originDictObj.value.name ||
            nowDictGroup.value.code !== originDictObj.value.code
        )
    })

    function switchDictGroupData(groupData: LocalDictGroup) {
        originDictObj.value = structuredClone(toRaw(groupData))
        nowDictGroup.value = structuredClone(toRaw(groupData))
    }

    function resetAll() {
        switchDictGroupData(EMPTY)
        // nowDictGroup.value = structuredClone(toRaw(originDictObj.value))
    }

    function modifyRowValue<T extends keyof LocalDictItem>(
        index: number,
        colKey: T,
        value: LocalDictItem[T],
    ) {
        nowDictGroup.value.children[index]![colKey] = value
    }

    function resetRowValue<T extends keyof LocalDictItem>(
        index: number,
        colKey: T,
        origin: LocalDictItem,
    ) {
        const item = nowDictGroup.value.children[index]!
        item[colKey] = origin[colKey]!
    }

    function deleteRow(index: number) {
        nowDictGroup.value.children.splice(index, 1)
    }

    function handleTableDataChange({ currentIndex, targetIndex }: DragSortContext<LocalDictItem>) {
        const list = nowDictGroup.value.children!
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
        nowDictGroup,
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
