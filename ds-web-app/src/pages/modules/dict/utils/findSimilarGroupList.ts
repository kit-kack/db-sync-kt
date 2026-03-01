import type { LocalDictGroup, LocalDictItem } from '../hooks/useGetDictData'

export interface SimilarGroup {
    code: string
    name: string
    matched: LocalDictItem[]
    leftCount: number
    rightCount: number
}

export const enum MatchMode {
    NonLimit = 'NonLimit',
    CurrentHasNewDict = 'CurrentHasNewDict',
    TargetHasUnlistDict = 'TargetHasUnlistDict',
}

export function findSimilarGroupList(
    groupDataMap: Record<string, LocalDictGroup>,
    dictItemList: Partial<LocalDictItem>[],
    mode: MatchMode,
): SimilarGroup[] {
    const result: SimilarGroup[] = []
    for (const group of Object.values(groupDataMap)) {
        if (!group.children) continue
        // 判断包含关系
        const matched: LocalDictItem[] = []
        const children = group.children
        let valid = true
        if (mode === MatchMode.CurrentHasNewDict || mode === MatchMode.NonLimit) {
            // target <= current
            for (const targetItem of children) {
                if (dictItemList.some((item) => isSameDictItem(item, targetItem))) {
                    matched.push(targetItem)
                } else if (mode !== MatchMode.NonLimit) {
                    // 不能 > current
                    valid = false
                    break
                }
            }
        } else {
            // current <= target
            for (const currentItem of dictItemList) {
                const targetItem = children.find((item) => isSameDictItem(currentItem, item))
                if (targetItem) {
                    matched.push(targetItem)
                } else {
                    // 不能 > target
                    valid = false
                    break
                }
            }
        }
        if (!valid) continue
        if (matched.length > 0) {
            result.push({
                code: group.code,
                name: group.name,
                matched,
                leftCount: matched.length,
                rightCount: Math.max(dictItemList.length, children.length),
            })
        }
    }

    // 排序 占比靠近排前面
    result.sort(
        (a, b) => Math.abs(a.leftCount - a.rightCount) - Math.abs(b.leftCount - b.rightCount),
    )

    return result
}

export function isSameDictItem(
    currentItem: Partial<LocalDictItem>,
    targetItem: Partial<LocalDictItem>,
) {
    return (
        currentItem.text == targetItem.text &&
        (currentItem.code === void 0 || currentItem.code == targetItem.code)
    )
}
