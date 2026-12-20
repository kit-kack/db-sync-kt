import { Autocomplete, Button, Group, Stack } from '@mantine/core'
import { useState } from 'react'

export interface GroupNameModalProps {
    doClose: () => void
    onConfirm: (groupName: string) => void
    /** 已有分组名称，供选择合并 */
    existingGroups?: string[]
    /** 初始分组名称（修改分组时预填） */
    initialValue?: string
}

export function GroupNameModal({
    doClose,
    onConfirm,
    existingGroups = [],
    initialValue = '',
}: GroupNameModalProps) {
    const [groupName, setGroupName] = useState(initialValue)
    const trimmed = groupName.trim()
    const canConfirm = trimmed.length > 0

    return (
        <Stack>
            <Autocomplete
                label="分组名称"
                placeholder="请输入分组名称，可输入已有分组名进行合并"
                data={existingGroups}
                value={groupName}
                onChange={setGroupName}
                autoFocus
                onKeyDown={(e) => {
                    if (e.key === 'Enter' && canConfirm) {
                        e.preventDefault()
                        onConfirm(trimmed)
                    }
                }}
            />
            <Group justify="flex-end">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button disabled={!canConfirm} onClick={() => onConfirm(trimmed)}>
                    确认
                </Button>
            </Group>
        </Stack>
    )
}
