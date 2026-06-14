import { useCallback, useMemo, useState } from 'react'

export const enum GroupSelectionMode {
    IDLE,
    SELECTING,
}

export interface UseGroupSelectionOptions {
    onApplyGroup: (groupName: string, tableNames: string[]) => void
}

export interface UseGroupSelectionReturn {
    mode: GroupSelectionMode
    selectedTableNames: Set<string>
    isSelected: (name: string) => boolean
    enterSelection: (firstTableName: string) => void
    toggleSelection: (tableName: string) => void
    exitSelection: () => void
    confirmGroup: (groupName: string) => void
}

export function useGroupSelection(options: UseGroupSelectionOptions): UseGroupSelectionReturn {
    const { onApplyGroup } = options
    const [mode, setMode] = useState<GroupSelectionMode>(GroupSelectionMode.IDLE)
    const [selectedTableNames, setSelectedTableNames] = useState<Set<string>>(new Set())

    const isSelected = useCallback(
        (name: string) => selectedTableNames.has(name),
        [selectedTableNames],
    )

    const enterSelection = useCallback((firstTableName: string) => {
        setMode(GroupSelectionMode.SELECTING)
        setSelectedTableNames(new Set([firstTableName]))
    }, [])

    const toggleSelection = useCallback((tableName: string) => {
        setSelectedTableNames((prev) => {
            const next = new Set(prev)
            if (next.has(tableName)) {
                next.delete(tableName)
            } else {
                next.add(tableName)
            }
            return next
        })
    }, [])

    const exitSelection = useCallback(() => {
        setMode(GroupSelectionMode.IDLE)
        setSelectedTableNames(new Set())
    }, [])

    const confirmGroup = useCallback(
        (groupName: string) => {
            if (selectedTableNames.size === 0) return
            onApplyGroup(groupName, Array.from(selectedTableNames))
        },
        [onApplyGroup, selectedTableNames],
    )

    return useMemo(
        () => ({
            mode,
            selectedTableNames,
            isSelected,
            enterSelection,
            toggleSelection,
            exitSelection,
            confirmGroup,
        }),
        [
            mode,
            selectedTableNames,
            isSelected,
            enterSelection,
            toggleSelection,
            exitSelection,
            confirmGroup,
        ],
    )
}
